import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/category-browser')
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
  const click = text => clickElement(`Array.from(document.querySelectorAll('button')).find(button => button.textContent.trim() === ${JSON.stringify(text)})`)
  const fill = (selector, value) => evaluate(`(() => { const input = document.querySelector(${JSON.stringify(selector)}); input.value = ${JSON.stringify(value)}; input.dispatchEvent(new Event('input', {bubbles:true})); input.dispatchEvent(new Event('change', {bubbles:true})); })()`)

  let categoryRequests = 0
  let filtered = false
  await send('Fetch.enable', { patterns: [{ urlPattern: '*/api/v1/*' }] })
  socket.addEventListener('message', async event => {
    const message = JSON.parse(event.data)
    if (message.method !== 'Fetch.requestPaused') return
    const { requestId, request } = message.params
    const url = new URL(request.url)
    let body = { items: [], hasMore: false, nextCursor: null }
    if (url.pathname.endsWith('/categories')) {
      categoryRequests++
      body = [
        { code: 'new_category', label: '数据库新增分类', publishable: true },
        { code: 'feature', label: '数据库改名专题', publishable: false },
      ]
    }
    if (url.searchParams.get('category') === 'feature') filtered = true
    if (url.pathname.endsWith('/unread-count')) body = { count: 0 }
    await send('Fetch.fulfillRequest', { requestId, responseCode: 200,
      responseHeaders: [{ name: 'Content-Type', value: 'application/json' }],
      body: Buffer.from(JSON.stringify(body)).toString('base64') })
  })
  const origin = process.env.CATEGORY_TEST_URL || 'http://127.0.0.1:5183'
  await send('Page.navigate', { url: origin + '/#/pages/campus/index' })
  await wait(`document.querySelectorAll('.filter').length === 3`, '首页使用接口分类')
  assert.deepEqual(await evaluate(`Array.from(document.querySelectorAll('.filter')).map(x => x.textContent.trim())`),
    ['全部', '数据库新增分类', '数据库改名专题'])
  assert.equal(await evaluate(`document.body.innerText.includes('校花校草')`), false)
  await clickElement(`Array.from(document.querySelectorAll('.filter')).find(x => x.textContent === '数据库改名专题')`)
  await wait(`document.querySelector('.filter.current')?.textContent === '数据库改名专题'`, '只读分类可以筛选')
  await evaluate(`uni.setStorageSync('campus-wall-session', 'browser-fixture')`)
  await send('Page.reload')
  await wait(`performance.getEntriesByType('navigation')[0]?.type === 'reload' && document.querySelectorAll('.filter').length === 3`, '登录态下首页渲染')
  await clickElement(`document.querySelector('.plus')`)
  await wait(`document.querySelectorAll('.category-choice').length === 1`, '底部发布仅展示允许发布分类')
  assert.equal(await evaluate(`document.querySelector('.category-choice').textContent.trim()`), '数据库新增分类')
  assert.ok(await evaluate(`(() => {
    const grid = document.querySelector('.category-choices')
    return Math.abs(grid.clientWidth - 3 * grid.querySelector('.category-choice').getBoundingClientRect().width - 20) <= 1
  })()`), '发布分类每行三列')
  await clickElement(`document.querySelector('.sheet-close')`)
  await wait(`!document.querySelector('.sheet-mask')`, '关闭发布分类弹层')
  await clickElement(`document.querySelector('.plus')`)
  await wait(`document.querySelectorAll('.category-choice').length === 1`, '重新打开保留可发布分类')
  await clickElement(`document.querySelector('.category-choice')`)
  await wait(`document.querySelector('.publish-page') !== null`, '选择动态分类进入发布页')
  await clickElement(`document.querySelector('.form-row')`)
  await wait(`document.querySelectorAll('.category-choice').length === 1`, '发布页分类选择器')
  assert.ok(await evaluate(`document.querySelector('.category-choices .chosen .check') && !!document.querySelector('.sheet-close')`), '发布页标出当前分类并保留关闭入口')
  assert.equal(await evaluate(`document.querySelector('.category-choice').textContent.trim()`), '数据库新增分类')
  assert.ok(categoryRequests >= 3)
  assert.ok(filtered, '只读分类筛选参数应发送到接口')
  assert.equal(runtimeErrors, 0, '运行时错误')
  await writeFile(resolve(log, 'publish-categories.png'), Buffer.from((await send('Page.captureScreenshot', { format: 'png' })).data, 'base64'))
  console.log('用户端分类浏览器验证通过：数据库分类、改名专题、只读筛选、两个发布选择器；运行时错误 0')
  await send('Browser.close', {}, null)
} finally {
  socket?.close()
  chrome.kill()
}
