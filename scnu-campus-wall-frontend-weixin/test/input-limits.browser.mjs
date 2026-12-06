import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/input-limits-browser')
await mkdir(log, { recursive: true })
const chrome = spawn(process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', [
  '--headless=new', '--disable-gpu', '--no-first-run', '--no-default-browser-check',
  '--remote-debugging-port=0', `--user-data-dir=${resolve(log, 'profile-' + Date.now())}`,
], { windowsHide: true, stdio: ['ignore', 'ignore', 'pipe'] })
let socket
try {
  const debuggerUrl = await new Promise((accept, reject) => {
    const timer = setTimeout(() => reject(new Error('Chrome 启动超时')), 15000)
    chrome.once('error', () => { clearTimeout(timer); reject(new Error('无法启动本机 Chrome')) })
    chrome.stderr.on('data', buffer => {
      const match = buffer.toString().match(/DevTools listening on (ws:\/\/[^\s]+)/)
      if (match) { clearTimeout(timer); accept(match[1]) }
    })
  })
  socket = new WebSocket(debuggerUrl)
  await new Promise((accept, reject) => { socket.addEventListener('open', accept, { once: true }); socket.addEventListener('error', reject, { once: true }) })
  let sequence = 0
  let sessionId
  let runtimeErrors = 0
  const pending = new Map()
  const send = (method, params = {}, targetSession = sessionId) => new Promise((accept, reject) => {
    const id = ++sequence
    pending.set(id, { accept, reject })
    socket.send(JSON.stringify({ id, method, params, ...(targetSession ? { sessionId: targetSession } : {}) }))
  })
  socket.addEventListener('message', event => {
    const message = JSON.parse(event.data)
    if (message.id && pending.has(message.id)) {
      const task = pending.get(message.id)
      pending.delete(message.id)
      message.error ? task.reject(new Error('浏览器协议调用失败')) : task.accept(message.result)
    }
    if (message.method === 'Runtime.exceptionThrown') runtimeErrors++
    if (message.method === 'Page.javascriptDialogOpening') void send('Page.handleJavaScriptDialog', { accept: true })
  })
  const target = await send('Target.createTarget', { url: 'about:blank' })
  sessionId = (await send('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await send('Page.enable')
  await send('Runtime.enable')
  await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false })
  const evaluate = async expression => {
    const result = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
    if (result.exceptionDetails) throw new Error('页面测试脚本执行失败')
    return result.result.value
  }
  const wait = async (expression, description) => {
    const deadline = Date.now() + 20000
    while (Date.now() < deadline) {
      if (await evaluate(expression)) return
      await new Promise(accept => setTimeout(accept, 100))
    }
    const failureShot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'failure.png'), Buffer.from(failureShot.data, 'base64'))
    console.error(await evaluate('document.body.innerText'))
    throw new Error('等待失败：' + description)
  }
  const clickElement = async expression => {
    const point = await evaluate(`(() => { const element = ${expression}; if (!element) return null; element.scrollIntoView({block:'center'}); const rect = element.getBoundingClientRect(); return {x:rect.x+rect.width/2,y:rect.y+rect.height/2}; })()`)
    assert.ok(point, '操作按钮应存在')
    await send('Input.dispatchMouseEvent', { type: 'mousePressed', ...point, button: 'left', clickCount: 1 })
    await send('Input.dispatchMouseEvent', { type: 'mouseReleased', ...point, button: 'left', clickCount: 1 })
  }
  const click = text => clickElement(`Array.from(document.querySelectorAll('button, uni-button')).find(button => button.textContent.trim() === ${JSON.stringify(text)})`)
  const fill = (selector, value) => evaluate(`(() => { const input = document.querySelector(${JSON.stringify(selector)}); input.value = ${JSON.stringify(value)}; input.dispatchEvent(new Event('input', {bubbles:true})); input.dispatchEvent(new Event('change', {bubbles:true})); })()`)

  const searchQueries = []
  await send('Fetch.enable', { patterns: [{ urlPattern: '*/api/v1/*' }] })
  socket.addEventListener('message', async event => {
    const message = JSON.parse(event.data)
    if (message.method !== 'Fetch.requestPaused') return
    const { requestId, request } = message.params
    const url = new URL(request.url)
    let body = { items: [], hasMore: false, nextCursor: null }
    if (url.pathname.endsWith('/categories')) {
      body = [
        { code: 'new_category', label: '数据库新增分类', publishable: true },
        { code: 'feature', label: '数据库改名专题', publishable: false },
      ]
    }
    if (url.pathname.endsWith('/posts') && url.searchParams.get('q')) searchQueries.push(url.searchParams.get('q'))
    if (url.pathname.endsWith('/unread-count')) body = { count: 0 }
    await send('Fetch.fulfillRequest', { requestId, responseCode: 200,
      responseHeaders: [{ name: 'Content-Type', value: 'application/json' }],
      body: Buffer.from(JSON.stringify(body)).toString('base64') })
  })
  const origin = process.env.INPUT_LIMITS_TEST_URL || 'http://127.0.0.1:5184'
  await send('Page.navigate', { url: origin + '/#/pages/campus/index' })
  await wait(`document.querySelector('.campus-page') || document.querySelector('.plus')`, '首页渲染')
  await evaluate(`uni.setStorageSync('campus-wall-session', 'browser-fixture')`)
  await evaluate(`uni.reLaunch({ url: '/pages/publish/index?category=new_category' })`)
  await wait(`document.querySelector('.publish-page')`, '发布页渲染')
  await clickElement(`Array.from(document.querySelectorAll('.form-row')).find(x => x.textContent.includes('联系方式'))`)
  await wait(`document.querySelector('.account-input input')`, '联系账号输入框')
  assert.equal(await evaluate(`document.querySelector('.account-input input').maxLength`), 15, 'QQ 上限为 15')
  await fill('.account-input input', '1234')
  await click('确定')
  await wait(`document.body.innerText.includes('请输入有效的微信或 QQ 联系方式')`, 'QQ 最短长度校验')
  assert.ok(await evaluate(`document.querySelector('.account-input input') !== null`))
  await fill('.account-input input', '123456789012345')
  await click('确定')
  await wait(`!document.querySelector('.account-input input')`, '15 位 QQ 保存')
  await clickElement(`Array.from(document.querySelectorAll('.form-row')).find(x => x.textContent.includes('联系方式'))`)
  await click('微信')
  await wait(`document.querySelector('.account-input input').maxLength === 32`, '微信上限为 32')
  await fill('.account-input input', 'a'.repeat(32))
  await click('确定')
  await wait(`!document.querySelector('.account-input input')`, '32 位微信保存')
  await evaluate(`uni.reLaunch({ url: '/pages/discover/index' })`)
  await wait(`document.querySelector('.search-input input')`, '搜索页渲染')
  assert.equal(await evaluate(`document.querySelector('.search-input input').maxLength`), 60)
  await fill('.search-input input', 'a'.repeat(61))
  await evaluate(`document.querySelector('.search-input input').dispatchEvent(new KeyboardEvent('keyup', {key:'Enter',keyCode:13,bubbles:true}))`)
  await wait(`document.body.innerText.includes('搜索条件最多 60 个字符')`, '搜索超长提示')
  assert.equal(searchQueries.length, 0, '超长搜索不发请求')
  await new Promise(accept => setTimeout(accept, 1800))
  await fill('.search-input input', '😀')
  await evaluate(`document.querySelector('.search-input input').dispatchEvent(new KeyboardEvent('keyup', {key:'Enter',keyCode:13,bubbles:true}))`)
  await wait(`document.body.innerText.includes('请输入至少 2 个字符')`, '单个 emoji 不满足最短长度')
  assert.equal(searchQueries.length, 0)
  await new Promise(accept => setTimeout(accept, 1800))
  await fill('.search-input input', '😀'.repeat(30))
  await evaluate(`document.querySelector('.search-input input').dispatchEvent(new KeyboardEvent('keyup', {key:'Enter',keyCode:13,bubbles:true}))`)
  await wait(`document.querySelector('.discover-empty')`, '搜索边界值请求完成')
  assert.deepEqual(searchQueries, ['😀'.repeat(30)], '30 个 emoji 在 60 长度内可搜索')
  assert.equal(runtimeErrors, 0, '运行时错误')
  console.log('输入限制浏览器验证通过：QQ 长度与格式、微信 32 位、搜索超长提示；运行时错误 0')
  await send('Browser.close', {}, null)
} finally {
  socket?.close()
  chrome.kill()
}

