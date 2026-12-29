import { spawn } from 'node:child_process'
import { createServer } from 'node:net'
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
const port = await new Promise(resolve => { const server = createServer(); server.listen(0, '127.0.0.1', () => { const port = server.address().port; server.close(() => resolve(port)) }) })
const vite = spawn(process.execPath, ['node_modules/vite/bin/vite.js', '--host', '127.0.0.1', '--port', String(port), '--strictPort'], { windowsHide:true, stdio:'ignore', env:{...process.env, UNI_PLATFORM:'h5', CAMPUS_WALL_BACKEND:process.env.CHAT_BACKEND} })
const origin = 'http://127.0.0.1:' + port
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
  let countRequests = 0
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
    if (message.method === 'Network.requestWillBeSent' && new URL(message.params.request.url).pathname.endsWith('/unread-count')) countRequests++
    if (message.method === 'Runtime.exceptionThrown') runtimeErrors++
    if (message.method === 'Network.responseReceived' && message.params.response.status >= 400) console.error('HTTP', message.params.response.status, new URL(message.params.response.url).pathname)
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


  const deadline = Date.now()+20000
  while (true) { try { if((await fetch(origin)).ok) break } catch {} if(Date.now()>deadline) throw new Error('Vite未启动'); await new Promise(r=>setTimeout(r,100)) }
  const call = async (path, token, body, method='POST') => {
    const response = await fetch(process.env.CHAT_BACKEND+'/api/v1'+path,{method,headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{})},...(body?{body:JSON.stringify(body)}:{})})
    assert.equal(response.status,200); return response.json()
  }
  const a=await call('/dev/sessions',null,{account:'student-a'}), b=await call('/dev/sessions',null,{account:'student-b'})
  const chat=await call('/chats',a.token,{peerId:'student-b'})
  await call('/chats/'+chat.id+'/messages',a.token,{clientMessageId:crypto.randomUUID(),content:'历史消息'})
  async function page(token) {
    const context=await send('Target.createBrowserContext',{},null)
    const target=await send('Target.createTarget',{url:'about:blank',browserContextId:context.browserContextId},null)
    sessionId=(await send('Target.attachToTarget',{targetId:target.targetId,flatten:true},null)).sessionId
    await send('Page.enable'); await send('Runtime.enable'); await send('Network.enable')
    await send('Emulation.setDeviceMetricsOverride',{width:390,height:844,deviceScaleFactor:1,mobile:true})
    await send('Page.navigate',{url:origin+'/#/pages/messages/index'})
    await wait("typeof uni !== 'undefined'",'uni启动')
    await evaluate('uni.setStorageSync("campus-wall-session",'+JSON.stringify(token)+')')
    await send('Page.reload')
    await wait("document.querySelector('.conversation') !== null",'真实会话列表')
    await clickElement("document.querySelector('.conversation')")
    assert.equal(await evaluate("document.querySelector('.connection-status') === null"),true,'不展示常驻连接状态')
    await wait("document.querySelector('.bubble')?.textContent.includes('历史消息')",'历史消息渲染')
    return sessionId
  }
  const first=await page(a.token), second=await page(b.token)
  sessionId=first
  await wait("Array.from(document.querySelectorAll('.read-status')).some(el=>el.textContent==='已读')",'已读回执渲染')
  sessionId=second
  await fill('.composer input','浏览器实时消息'); await click('发送')
  await wait("Array.from(document.querySelectorAll('.bubble')).some(el=>el.textContent==='浏览器实时消息')",'发送显示')
  sessionId=first
  await wait("Array.from(document.querySelectorAll('.bubble')).some(el=>el.textContent==='浏览器实时消息')",'对方实时接收')
  assert.equal(await evaluate('document.documentElement.scrollWidth <= innerWidth'),true)
  const shot=await send('Page.captureScreenshot',{format:'png'});await writeFile(resolve(log,'live-chat.png'),Buffer.from(shot.data,'base64'))
  sessionId=second
  await evaluate('uni.reLaunch({url:"/pages/messages/index"})')
  await wait("document.querySelector('.assistant-pin .chat-preview')?.textContent === '校园墙助手暂未开放'",'未配置助手的置顶预览')
  await wait("document.querySelector('.conversation .chat-preview')?.textContent.includes('浏览器实时消息')",'私信会话预览更新')
  const summary=await call('/chats',b.token,null,'GET')
  assert.equal(summary.items.find(item=>item.id===chat.id).unread,0,'实际展示后清除未读')
  await wait("document.querySelector('.nav-badge') === null",'零未读隐藏角标')
  for (let index=0;index<101;index++) await call('/chats/'+chat.id+'/messages',a.token,{clientMessageId:crypto.randomUUID(),content:'角标测试'+index})
  await wait("document.querySelector('.nav-badge')?.textContent === '99'",'实时角标封顶99')
  await wait("document.querySelector('.chat-badge')?.textContent === '99'",'会话角标封顶99')
  assert.equal((await call('/chats/unread-count',b.token,null,'GET')).count,101,'真实总数不截断')
  await clickElement("document.querySelector('.conversation')")
  await wait("Array.from(document.querySelectorAll('.bubble')).some(el=>el.textContent==='角标测试100')",'新消息渲染')
  await evaluate('uni.reLaunch({url:"/pages/messages/index"})')
  await wait("document.querySelector('.conversation') !== null && document.querySelector('.nav-badge') === null",'已读后角标清零')
  const post=process.env.INBOX_TEST_POST
  assert.ok(post,'后端提供已审核帖子')
  await call('/posts/'+post+'/like',a.token,{active:true},'PUT')
  await wait("document.querySelector('.nav-badge')?.textContent === '1'",'点赞通过推送更新总数')
  await wait("document.querySelector('.option-badge')?.textContent === '1'",'点赞分类角标更新')
  await call('/posts/'+post+'/like',a.token,{active:false},'PUT')
  await wait("document.querySelector('.nav-badge') === null",'取消点赞推送清零')
  // 保持在线超过旧轮询周期，验证不会周期性请求计数。
  await new Promise(resolve=>setTimeout(resolve,11000))
  assert.equal(countRequests,0,'浏览器没有任何未读数HTTP查询')
  assert.equal(runtimeErrors,0,'运行时错误')
  console.log('通过：真实HTTP与WebSocket、双身份历史渲染、发送和实时接收、会话预览、窄屏布局、101条封顶99、已读清零、点赞与取消推送、无计数HTTP请求；运行时错误0')
  await send('Browser.close',{},null);
} finally { socket?.close(); chrome.kill(); vite.kill(); }
