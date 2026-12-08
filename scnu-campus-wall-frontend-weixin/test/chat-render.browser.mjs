import { spawn } from 'node:child_process'
import { createServer } from 'node:http'
import { mkdir } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 独立本地接口模拟慢请求，不连接项目后端或写入业务数据。
const rows = Array.from({ length: 40 }, (_, index) => ({ id: 'm' + index, conversationId: 'render-test', seq: String(index + 1), senderId: 'peer', content: '首屏历史消息 ' + index, createdAt: '2026-12-08T00:00:00Z' }))
const chat = { id: 'render-test', name: '渲染测试', peerId: 'peer', readSeq: '0', peerReadSeq: '0', unread: 0, latest: rows.at(-1) }
let fail = false
const backend = createServer((request, response) => {
  const url = new URL(request.url, 'http://localhost')
  let result = {}
  let delay = 0
  if (url.pathname.endsWith('/messages')) {
    result = { items: url.searchParams.has('afterSeq') ? [] : rows, hasMore: false }
    delay = url.searchParams.has('afterSeq') ? 800 : 300
  } else if (url.pathname.endsWith('/chats/render-test')) { result = chat; delay = 150 }
  else if (url.pathname.endsWith('/chats')) result = { items: [chat], hasMore: false }
  else if (url.pathname.endsWith('/read')) result = { throughSeq: '40' }
  else result = { count: 0 }
  setTimeout(() => {
    response.writeHead(fail && url.pathname.endsWith('/chats/render-test') ? 500 : 200, { 'Content-Type': 'application/json' })
    response.end(JSON.stringify(result))
  }, delay)
})
await new Promise(resolve => backend.listen(0, '127.0.0.1', resolve))
const portServer = createServer()
await new Promise(resolve => portServer.listen(0, '127.0.0.1', resolve))
const port = portServer.address().port
await new Promise(resolve => portServer.close(resolve))
const vite = spawn(process.execPath, ['node_modules/vite/bin/vite.js', '--host', '127.0.0.1', '--port', String(port), '--strictPort'], { windowsHide: true, stdio: 'ignore', env: { ...process.env, UNI_PLATFORM: 'h5', CAMPUS_WALL_BACKEND: 'http://127.0.0.1:' + backend.address().port } })
const log = resolve('../log/chat-render-browser')
await mkdir(log, { recursive: true })
const chrome = spawn(process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', ['--headless=new', '--disable-gpu', '--no-first-run', '--disable-background-networking', '--remote-debugging-pipe', '--user-data-dir=' + resolve(log, 'profile-' + Date.now())], { windowsHide: true, stdio: ['ignore', 'ignore', 'ignore', 'pipe', 'pipe'] })
let sequence = 0, sessionId, buffer = '', errors = 0
const pending = new Map()
const send = (method, params = {}, targetSession = sessionId) => new Promise((resolve, reject) => {
  const id = ++sequence
  const timer = setTimeout(() => { pending.delete(id); reject(new Error('CDP 超时：' + method)) }, 15000)
  pending.set(id, { resolve, reject, timer })
  chrome.stdio[3].write(JSON.stringify({ id, method, params, ...(targetSession ? { sessionId: targetSession } : {}) }) + '\0')
})
chrome.stdio[4].on('data', chunk => {
  buffer += chunk.toString()
  let end
  while ((end = buffer.indexOf('\0')) >= 0) {
    const message = JSON.parse(buffer.slice(0, end)); buffer = buffer.slice(end + 1)
    if (pending.has(message.id)) {
      const task = pending.get(message.id); pending.delete(message.id); clearTimeout(task.timer)
      message.error ? task.reject(new Error(message.error.message)) : task.resolve(message.result)
    }
    if (message.method === 'Runtime.exceptionThrown') errors++
  }
})
const evaluate = async expression => {
  const result = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
  assert.ok(!result.exceptionDetails, JSON.stringify(result.exceptionDetails))
  return result.result.value
}
const wait = async expression => {
  const deadline = Date.now() + 20000
  while (Date.now() < deadline) {
    if (await evaluate(expression)) return
    await new Promise(resolve => setTimeout(resolve, 30))
  }
  throw new Error('等待失败：' + expression)
}
try {
  const deadline = Date.now() + 20000
  while (true) {
    try { if ((await fetch('http://127.0.0.1:' + port)).ok) break } catch {}
    assert.ok(Date.now() < deadline, 'Vite 启动超时')
    await new Promise(resolve => setTimeout(resolve, 100))
  }
  const { targetId } = await send('Target.createTarget', { url: 'about:blank' })
  sessionId = (await send('Target.attachToTarget', { targetId, flatten: true })).sessionId
  await send('Page.enable'); await send('Runtime.enable')
  await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  await send('Page.navigate', { url: 'http://127.0.0.1:' + port })
  await wait("typeof uni !== 'undefined'")
  await evaluate("uni.setStorageSync('campus-wall-session','local-render-test'); uni.reLaunch({url:'/pages/chat/index?id=render-test'})")
  await wait("document.querySelector('.initial-loading') !== null")
  assert.equal(await evaluate("getComputedStyle(document.querySelector('.message-scroll')).visibility"), 'hidden')
  const composerY = await evaluate("document.querySelector('.composer').getBoundingClientRect().top")
  await wait("document.querySelectorAll('.bubble').length === 40 && !document.querySelector('.initial-loading')")
  assert.equal(await evaluate("getComputedStyle(document.querySelector('.message-scroll')).visibility"), 'visible')
  assert.equal(await evaluate("document.querySelector('.composer').getBoundingClientRect().top"), composerY)
  const positions = await evaluate(`new Promise(resolve => {
    const samples = [];
    function sample() {
      samples.push(document.querySelector('#message-bottom').getBoundingClientRect().bottom);
      if (samples.length < 12) requestAnimationFrame(sample); else resolve(samples);
    }
    requestAnimationFrame(sample);
  })`)
  assert.ok(Math.max(...positions) - Math.min(...positions) < 1, '消息显示后不再跳动')
  assert.ok(positions[0] <= composerY + 1, '最新消息应定位在输入框上方')
  fail = true
  await evaluate("uni.reLaunch({url:'/pages/chat/index?id=render-test'})")
  await wait("document.querySelector('.missing uni-button, .missing button') !== null")
  fail = false
  await evaluate("document.querySelector('.missing uni-button, .missing button').click()")
  await wait("document.querySelectorAll('.bubble').length === 40 && !document.querySelector('.initial-loading')")
  assert.equal(errors, 0, '无运行时异常')
  console.log('通过：390px H5 慢请求首屏、消息定位、输入框稳定、连续12帧无跳动、失败重试；运行时异常0')
} finally {
  chrome.kill(); vite.kill(); backend.closeAllConnections(); backend.close()
  for (const task of pending.values()) clearTimeout(task.timer)
}
