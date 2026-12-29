import { spawn } from 'node:child_process'
import { createServer } from 'node:http'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 仅使用本地模拟接口，验证长消息不会撑大列表条目。
let preview = '简短回答'
const longAnswer = ('南海校园图书馆服务说明\n' + '详细说明'.repeat(80) + '\n').repeat(8)
let finishAnswer
const chats = ['普通私信', '多行私信', '长名称'.repeat(40)].map((name, index) => ({
  id: 'list-' + index, name, peerId: 'peer', unread: index === 1 ? 12 : 0,
  readSeq: '0', peerReadSeq: '0', latest: { content: index ? longAnswer : '你好', createdAt: '2026-12-27T00:00:00Z' },
}))
const backend = createServer((request, response) => {
  const path = new URL(request.url, 'http://localhost').pathname
  if (path.endsWith('/assistant') && request.method === 'POST') {
    response.writeHead(200, { 'Content-Type': 'text/event-stream' })
    response.write('data: text:' + encodeURIComponent('第一段回答') + '\n\n')
    finishAnswer = () => response.end('data: text:' + encodeURIComponent('\n后续回答') + '\n\ndata: done:\n\n')
    return
  }
  const result = path.endsWith('/assistant') ? { welcome: '欢迎提问', turns: [{ question: '图书馆', answer: preview, time: Date.now() }] }
    : path.endsWith('/chats') ? { items: chats, hasMore: false } : { count: 0 }
  response.writeHead(200, { 'Content-Type': 'application/json' })
  response.end(JSON.stringify(result))
})
await new Promise(resolve => backend.listen(0, '127.0.0.1', resolve))
const portServer = createServer()
await new Promise(resolve => portServer.listen(0, '127.0.0.1', resolve))
const port = portServer.address().port
await new Promise(resolve => portServer.close(resolve))
const vite = spawn(process.execPath, ['node_modules/vite/bin/vite.js', '--host', '127.0.0.1', '--port', String(port), '--strictPort'], { windowsHide: true, stdio: 'ignore', env: { ...process.env, UNI_PLATFORM: 'h5', CAMPUS_WALL_BACKEND: 'http://127.0.0.1:' + backend.address().port } })
const log = resolve('../log/messages-list-browser')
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
  await evaluate("uni.setStorageSync('campus-wall-session','local-list-test'); uni.reLaunch({url:'/pages/messages/index'})")
  await wait("document.querySelectorAll('.conversation').length === 3 && document.querySelector('.assistant-pin .chat-preview')?.textContent === '简短回答'")
  const originalHeight = await evaluate("document.querySelector('.assistant-pin').getBoundingClientRect().height")
  preview = longAnswer
  await evaluate("uni.reLaunch({url:'/pages/messages/index'})")
  await wait("document.querySelector('.assistant-pin .chat-preview')?.textContent.includes('南海校园图书馆')")
  for (const width of [320, 390, 430]) {
    await send('Emulation.setDeviceMetricsOverride', { width, height: 844, deviceScaleFactor: 1, mobile: true })
    await evaluate('new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)))')
    const metrics = await evaluate(`(() => {
      return [...document.querySelectorAll('.assistant-pin, .conversation')].map(row => {
        const rect = row.getBoundingClientRect();
        const text = row.querySelector('.chat-preview').getBoundingClientRect();
        const avatar = row.querySelector('.assistant-icon, .avatar').getBoundingClientRect();
        return { height: rect.height, textHeight: text.height, avatarWidth: avatar.width, overflow: rect.right > innerWidth + 1 };
      });
    })()`)
    console.log(JSON.stringify({ width, originalHeight, metrics }))
    assert.ok(metrics.every(row => Math.abs(row.height - metrics[0].height) < 1), '所有会话条目高度一致')
    assert.ok(metrics.every(row => row.textHeight < 25), '多行消息只显示单行预览')
    assert.ok(metrics.every(row => !row.overflow), '长文本不撑宽列表')
    assert.ok(metrics.every(row => Math.abs(row.avatarWidth - metrics[0].avatarWidth) < 1), '头像宽度一致')
    if (width === 390) assert.ok(Math.abs(metrics[0].height - originalHeight) < 1, '多轮长回答不撑大条目')
  }
  assert.equal(await evaluate("document.querySelector('.assistant-pin .chat-name').textContent"), '校园墙助手')
  await evaluate("document.querySelector('.assistant-pin').click()")
  await wait("document.querySelector('.compose input') !== null")
  await wait("document.querySelectorAll('.thread .message-row').length === 3")
  assert.equal(await evaluate("document.querySelectorAll('.thread .assistant-icon').length"), 2, '欢迎语与历史回答有助手头像')
  assert.equal(await evaluate("document.querySelectorAll('.thread .mine .avatar').length"), 1, '历史提问有用户头像')
  assert.equal(await evaluate("document.querySelectorAll('.message-time').length"), 1, '历史消息显示时间')
  for (const width of [320, 390, 430]) {
    await send('Emulation.setDeviceMetricsOverride', { width, height:844, deviceScaleFactor:1, mobile:true })
    await evaluate('new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)))')
    assert.equal(await evaluate(`(() => {
      const rows = [...document.querySelectorAll('.thread .message-row')];
      return rows.every(row => {
        const avatar = row.querySelector('.assistant-icon, .avatar').getBoundingClientRect();
        const bubble = row.querySelector('.bubble').getBoundingClientRect();
        return avatar.width > 28 && avatar.width < 40 && bubble.left >= 0 && bubble.right <= innerWidth
          && (row.classList.contains('mine') ? avatar.left > bubble.right : avatar.right < bubble.left);
      });
    })()`), true, '双方头像显示在对应侧，长回答不溢出')
  }
  await evaluate(`(() => {
    const input = document.querySelector('.compose input');
    input.value = '你好'; input.dispatchEvent(new Event('input', { bubbles:true }));
  })()`)
  await evaluate("document.querySelector('.send-button').click()")
  await wait("document.querySelectorAll('.answer')[1]?.textContent === '第一段回答'")
  assert.equal(await evaluate("document.querySelectorAll('.thread .mine .avatar').length"), 2, '流式过程中提问有头像')
  assert.equal(await evaluate("document.querySelectorAll('.thread .assistant-icon').length"), 3, '流式过程中回答有头像')
  finishAnswer()
  await wait("document.querySelectorAll('.answer')[1]?.textContent.includes('后续回答') && document.querySelector('.send-button').textContent === '发送'")
  const screenshot = await send('Page.captureScreenshot', { format:'png' })
  await writeFile(resolve(log, 'assistant-chat.png'), Buffer.from(screenshot.data, 'base64'))
  assert.equal(errors, 0, '无运行时异常')
  console.log('通过：长文本、多行消息、三种手机宽度下会话大小一致，助手名称及点击跳转正常，运行时异常0')
} finally {
  chrome.kill(); vite.kill(); backend.closeAllConnections(); backend.close()
  for (const task of pending.values()) clearTimeout(task.timer)
}
