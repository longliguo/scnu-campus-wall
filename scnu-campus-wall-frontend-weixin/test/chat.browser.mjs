import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/chat-browser')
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


  const origin = process.env.TEST_ORIGIN || 'http://127.0.0.1:5198'
  // 现有消息页从接口读取登录用户的会话。每种宽度从相同的未读状态开始。
  await send('Page.addScriptToEvaluateOnNewDocument', { source: "localStorage.setItem('campus-wall-session', crypto.randomUUID())" })
  await send('Fetch.enable', { patterns: [{ urlPattern: '*/api/v1/*' }] })
  let chats, messages
  socket.addEventListener('message', async event => {
    const message = JSON.parse(event.data)
    if (message.method !== 'Fetch.requestPaused') return
    const { requestId, request } = message.params
    const url = new URL(request.url)
    let body = { items: [], hasMore: false }
    if (url.pathname.endsWith('/chats')) body.items = chats
    if (url.pathname.endsWith('/chats/room-0')) body = chats[0]
    if (url.pathname.endsWith('/messages')) {
      if (request.method === 'POST') {
        body = { ...messages[0], id: 'sent', seq: '2', senderId: 'me', ...JSON.parse(request.postData) }
        messages.push(body)
        chats[0].latest = body
      } else body.items = messages.filter(row => Number(row.seq) > Number(url.searchParams.get('afterSeq')))
    }
    if (url.pathname.endsWith('/read')) {
      body = JSON.parse(request.postData)
      chats[0].readSeq = body.throughSeq
      chats[0].unread = 0
    }
    if (url.pathname.endsWith('/assistant')) body = { welcome: '校园墙助手暂未开放', turns: [] }
    await send('Fetch.fulfillRequest', { requestId, responseCode: 200,
      responseHeaders: [{ name: 'Content-Type', value: 'application/json' }],
      body: Buffer.from(JSON.stringify(body)).toString('base64') })
  })
  for (const width of [320,390,520]) {
    messages = [{ id: 'first', conversationId: 'room-0', seq: '1', senderId: 'peer', content: '明天一起自习吗？', createdAt: new Date().toISOString() }]
    chats = Array.from({ length: 4 }, (_, index) => ({ id: 'room-' + index, name: '同学 ' + index,
      readSeq: '0', peerReadSeq: '0', unread: index ? 0 : 1, latest: index ? null : messages[0] }))
    await send('Emulation.setDeviceMetricsOverride', {width,height:844,deviceScaleFactor:1,mobile:true});
    await send('Page.navigate', {url:origin+'/?width='+width+'#/pages/messages/index'});
    await wait("document.querySelectorAll('.conversation').length === 4", '会话列表');
    assert.equal(await evaluate('document.documentElement.scrollWidth <= innerWidth'),true);
    assert.equal(await evaluate("document.querySelector('.chat-heading, .demo-note') === null"),true);
    assert.equal(await evaluate("document.querySelectorAll('.conversation .avatar').length"),4);
    assert.equal(await evaluate("getComputedStyle(document.querySelector('.conversation'),'::before').backgroundColor"),'rgb(224, 233, 241)');
    assert.ok(await evaluate("document.querySelector('.chat-badge').getBoundingClientRect().height <= 20"));
    await clickElement("document.querySelector('.conversation')");
    await wait("document.querySelector('.composer input') && !document.querySelector('.initial-loading')", '聊天输入框和历史消息');
    assert.equal(await evaluate("document.querySelector('.send-button').getAttribute('disabled') !== null"),true);
    assert.equal(await evaluate("document.querySelector('.preview-banner, .chat-intro') === null"),true);
    assert.ok(await evaluate("document.querySelector('.message-row .avatar') !== null"));
    assert.ok(await evaluate("Array.from(document.querySelectorAll('.message-row .avatar')).every(el => Math.abs(el.getBoundingClientRect().width - 68 * innerWidth / 750) < 1 && getComputedStyle(el).borderRadius === '50%')"));
    await fill('.composer input', '明天图书馆见');
    await click('发送');
    await wait("Array.from(document.querySelectorAll('.bubble')).some(el=>el.textContent==='明天图书馆见')", '发送消息');
    await wait("document.querySelector('.composer input').value === ''", '发送后清空输入');
    const shot=await send('Page.captureScreenshot',{format:'png'});
    await writeFile(resolve(log,'chat-'+width+'.png'),Buffer.from(shot.data,'base64'));
    await evaluate('uni.navigateBack()');
    await wait("document.querySelector('.conversation .chat-preview')?.textContent.includes('明天图书馆见')", '返回更新会话预览');
    await wait("document.querySelector('.conversation')?.querySelector('.chat-badge') === null", '未读清除');
    assert.equal(chats[0].unread, 0, '已读请求应提交到接口')
    const list=await send('Page.captureScreenshot',{format:'png'});
    await writeFile(resolve(log,'list-'+width+'.png'),Buffer.from(list.data,'base64'));
  }
  assert.equal(runtimeErrors,0,'运行时错误');
  console.log('通过：320/390/520px 会话列表、聊天渲染、空输入禁用、发送、返回预览、清除未读；运行时错误 0');
  await send('Browser.close',{},null);
} finally { socket?.close(); chrome.kill(); }
