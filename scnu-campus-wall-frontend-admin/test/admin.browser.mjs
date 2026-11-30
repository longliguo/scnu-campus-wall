import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/admin-browser')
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
  await send('Page.navigate', { url: process.env.ADMIN_TEST_URL || 'http://127.0.0.1:5174' })
  await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '显示登录表单')
  assert.equal(await evaluate(`document.querySelector('input[name="password"]')?.type`), 'password')
  if (!process.argv.includes('--smoke')) {
    assert.ok(process.env.ADMIN_TEST_PASSWORD, '需通过环境变量提供测试账号密码')
    await fill('[name="username"]', 'operator')
    await fill('[name="password"]', process.env.ADMIN_TEST_PASSWORD)
    await click('登录')
    await wait(`document.querySelector('h1')?.textContent === '举报处理' && document.querySelectorAll('tbody tr').length === 1`, '登录后加载举报')
    await click('处理')
    await wait(`document.querySelector('dialog[open]') !== null`, '打开举报处理')
    await fill('[name="processingReason"]', '浏览器测试核实成立')
    await click('确认处理')
    await wait(`!document.querySelector('dialog[open]') && document.body.textContent.includes('举报已处理')`, '完成举报处理')
    await click('帖子管理')
    await wait(`document.querySelector('h1')?.textContent === '帖子管理' && document.querySelectorAll('tbody tr').length >= 20`, '帖子首屏')
    await evaluate('window.scrollTo(0, document.body.scrollHeight)')
    await wait(`document.querySelectorAll('tbody tr').length >= 40`, '触底追加第二页')
    await evaluate('window.scrollTo(0, document.body.scrollHeight)')
    await wait(`document.body.textContent.includes('已加载全部内容')`, '末页提示')
    assert.equal(await evaluate(`document.querySelectorAll('tbody tr').length`), 46)
    assert.equal(await evaluate(`window.__adminXss === true`), false)
    await clickElement(`document.querySelector('tbody tr button')`)
    await wait(`document.querySelector('dialog[open]') !== null`, '查看内容详情')
    assert.equal(await evaluate(`document.querySelector('dialog')?.textContent.includes('<img')`), true)
    await click('关闭')
    await wait(`document.querySelector('dialog[open]') === null`, '关闭内容详情')
    await evaluate('window.scrollTo(0,0)')
    await wait('window.scrollY === 0', '返回列表顶部')
    const screenshot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'admin-page.png'), Buffer.from(screenshot.data, 'base64'))
    const removedId = await evaluate(`document.querySelector('tbody tr').dataset.id`)
    await clickElement(`document.querySelector('tbody tr button[data-action="remove"]')`)
    await wait(`document.body.textContent.includes('内容已删除')`, '删除帖子反馈')
    await fill('[name="keyword"]', removedId)
    await click('查询')
    await wait(`document.body.textContent.includes('暂无内容')`, '已删除帖子不再展示')
    await click('评论管理')
    await wait(`document.querySelector('h1')?.textContent === '评论管理' && document.querySelectorAll('tbody tr').length === 2`, '评论列表')
    await clickElement(`document.querySelector('tbody tr button[data-action="remove"]')`)
    await wait(`document.querySelectorAll('tbody tr').length === 1`, '删除评论')
    await click('用户管理')
    await wait(`document.querySelector('h1')?.textContent === '用户管理' && document.querySelectorAll('tbody tr').length === 2`, '用户列表')
    await click('封禁')
    await wait(`document.querySelector('tbody')?.textContent.includes('已封禁') && Array.from(document.querySelectorAll('tbody button')).some(button => button.textContent.trim() === '解封' && !button.disabled)`, '封禁成功且列表刷新完成')
    await click('解封')
    await wait(`document.querySelectorAll('tbody tr').length === 2 && !document.querySelector('tbody')?.textContent.includes('已封禁') && Array.from(document.querySelectorAll('tbody button')).some(button => button.textContent.trim() === '封禁' && !button.disabled)`, '解封成功且列表刷新完成')
    await send('Network.clearBrowserCookies')
    await click('封禁')
    await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '过期会话首次写请求回到登录')
    await fill('[name="username"]', 'operator')
    await fill('[name="password"]', process.env.ADMIN_TEST_PASSWORD)
    await click('登录')
    await wait(`document.querySelector('h1')?.textContent === '用户管理' && document.querySelectorAll('tbody tr').length === 2`, '重新登录')
    assert.equal(await evaluate(`document.querySelector('tbody')?.textContent.includes('已封禁')`), false)
    await click('退出登录')
    await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '退出后返回登录')
    await send('Page.reload')
    await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '退出会话失效')
  }
  await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: false })
  assert.equal(await evaluate('document.documentElement.scrollWidth <= document.documentElement.clientWidth'), true)
  assert.equal(runtimeErrors, 0, '浏览器运行时错误应为零')
  console.log('PASS：登录渲染、桌面与窄屏布局' + (process.argv.includes('--smoke') ? '' : '、真实接口业务交互、分页、删除、举报、封禁解封及退出；运行时错误 0'))
  await send('Browser.close', {}, null)
} finally {
  socket?.close()
  chrome.kill()
}
