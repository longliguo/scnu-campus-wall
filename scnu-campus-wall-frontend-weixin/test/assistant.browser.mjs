import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/assistant-browser')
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
    const deadline = Date.now() + 7000
    while (Date.now() < deadline) {
      if (await evaluate(expression)) return
      await new Promise(accept => setTimeout(accept, 100))
    }
    const failureShot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'failure.png'), Buffer.from(failureShot.data, 'base64'))
    console.error(await evaluate('document.body.innerText.slice(0,120)'))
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


  const { createServer } = await import('node:http')
  const { readFile } = await import('node:fs/promises')
  let admin=true, called=0, tested=0, failSave=true, failLoad=true
  let finishAnswer
  const saved=[]
  const settings={configured:false,enabled:true,endpoint:'https://agents.example/v1/chat/completions'}
  const welcome='agents 配置的欢迎语 <img src=x onerror="window.assistantXss=true">'
  const server=createServer(async (req,res)=>{
    const path=req.url.split('?')[0]
    if(path.startsWith('/api/')) {
      res.setHeader('Content-Type','application/json')
      if(path==='/api/admin/v1/assistant') {
        if(req.method==='PUT') {
          let body='';for await(const chunk of req) body+=chunk
          const payload=JSON.parse(body)
          if(failSave) {failSave=false;res.statusCode=500;return res.end(JSON.stringify({message:'配置保存失败，请重试'}))}
          saved.push(payload);settings.endpoint=payload.endpoint;settings.enabled=payload.enabled;settings.configured=true
          return res.end()
        }
        if(failLoad) {failLoad=false;res.statusCode=503;return res.end(JSON.stringify({message:'配置加载失败'}))}
        return res.end(JSON.stringify(settings))
      }
      if(path==='/api/admin/v1/assistant/test') {tested++;return res.end()}
      if(path==='/api/v1/assistant' && req.method==='POST') {
        res.setHeader('Content-Type','text/event-stream'); called++
        if(called===1) return res.end('data: failure:retry\n\n')
        res.write('data: text:%E4%BD')
        finishAnswer=()=>res.end('data: text:%0AOK\n\ndata: done:\n\n')
        return setTimeout(()=>res.write('%A0%E5%A5%BD\n\n'),50)
      }
      return res.end(JSON.stringify({username:'demo',id:'a',items:[],hasMore:false,count:0,headerName:'X-Test',token:crypto.randomUUID(),welcome,turns:[]}))
    }
    try {
      const root=admin?'../scnu-campus-wall-frontend-admin/dist':'dist/build/h5'
      if(!/^\/[\w./-]*$/.test(path)||path.includes('..'))throw Error()
      res.setHeader('Content-Type',path.endsWith('.js')?'application/javascript':path.endsWith('.css')?'text/css':path.endsWith('.svg')?'image/svg+xml':'text/html')
      res.end(await readFile(root+(path==='/'?'/index.html':path)))
    } catch {res.writeHead(404);res.end()}
  })
  await new Promise(r=>server.listen(0,'127.0.0.1',r));server.unref()
  const url='http://127.0.0.1:'+server.address().port
  await send('Page.navigate',{url:url+'/#assistant'})
  await wait(`document.querySelector('.assistant-card [role=alert]')?.textContent.includes('配置加载失败')`,'配置加载失败反馈')
  await click('重试')
  await wait(`document.querySelector('.assistant-card input[type=url]')`,'admin')
  assert.equal(await evaluate(`document.querySelector('.assistant-card textarea') === null`),true)
  assert.deepEqual(await evaluate(`Array.from(document.querySelectorAll('.assistant-card label')).map(label=>label.firstChild.textContent.trim())`),['','接口地址','API Key'])
  assert.equal(await evaluate(`document.querySelector('.assistant-card').textContent.includes('模型名称') || document.querySelector('.assistant-card').textContent.includes('欢迎语')`),false)
  assert.equal(await evaluate(`document.querySelector('input[type=password]').value.length`),0)
  assert.equal(await evaluate(`Array.from(document.querySelectorAll('button')).find(button=>button.textContent.trim()==='测试已保存的连接').disabled`),true)
  for (const invalid of [
    'ftp://agents.example/v1/chat/completions', 'https://agents.example/chat',
    'https://agents.example/v1/chat/completions?extra=1', 'https:///v1/chat/completions',
    'https://agents.example:0/v1/chat/completions', 'https://agents.example:65536/v1/chat/completions',
    'https://agents.example:/v1/chat/completions', 'https://user@agents.example/v1/chat/completions',
  ]) {
    await fill('.assistant-card input[type=url]', invalid)
    assert.equal(await evaluate(`document.querySelector('.assistant-card input[type=url]').checkValidity()`), false, '接口地址格式校验')
  }
  for (const valid of ['http://127.0.0.1:8090/v1/chat/completions', 'https://[::1]:8090/agents/v1/chat/completions']) {
    await fill('.assistant-card input[type=url]', valid)
    assert.equal(await evaluate(`document.querySelector('.assistant-card input[type=url]').checkValidity()`), true)
  }
  await fill('.assistant-card input[type=url]',settings.endpoint)
  await fill('.assistant-card input[type=password]',crypto.randomUUID())
  await click('保存配置')
  await wait(`document.querySelector('.assistant-card [role=alert]')?.textContent.includes('配置保存失败')`,'保存失败反馈')
  assert.equal(await evaluate(`document.querySelector('input[type=password]').value.length > 0`),true)
  await click('保存配置')
  await wait(`document.body.innerText.includes('配置已保存')`,'保存成功')
  assert.equal(saved.length,1)
  assert.deepEqual(Object.keys(saved[0]).sort(),['apiKey','enabled','endpoint'])
  assert.equal(await evaluate(`document.querySelector('input[type=password]').value.length`),0)
  await click('保存配置')
  await wait(`document.body.innerText.includes('配置已保存')`,'保留原密钥')
  assert.equal(saved[1].apiKey,'')
  await fill('.assistant-card input[type=url]','https://other.example/v1/chat/completions')
  assert.equal(await evaluate(`document.querySelector('.assistant-card form').checkValidity()`),false,'更换地址必须重新输入密钥')
  await fill('.assistant-card input[type=password]',crypto.randomUUID())
  await click('保存配置')
  await wait(`document.body.innerText.includes('配置已保存')`,'保存新地址')
  assert.equal(saved[2].endpoint,'https://other.example/v1/chat/completions')
  await click('测试已保存的连接')
  await wait(`document.body.innerText.includes('连接成功，已收到完整回答')`,'测试连接反馈')
  assert.equal(tested,1)
  await send('Emulation.setDeviceMetricsOverride',{width:390,height:844,deviceScaleFactor:1,mobile:false})
  assert.equal(await evaluate('document.documentElement.scrollWidth <= document.documentElement.clientWidth'),true)
  const adminShot=await send('Page.captureScreenshot',{format:'png'})
  await writeFile(resolve(log,'admin-assistant.png'),Buffer.from(adminShot.data,'base64'))
  console.log('PASS：admin 仅保留开关、地址和密钥；加载/保存失败重试、密钥保留与地址变更校验、测试连接和窄屏渲染')
  admin=false
  await send('Page.addScriptToEvaluateOnNewDocument',{source:`localStorage.setItem('campus-wall-session',crypto.randomUUID())`})
  await send('Emulation.setDeviceMetricsOverride',{width:390,height:844,deviceScaleFactor:1,mobile:true})
  await send('Page.navigate',{url:url+'/?mobile#/pages/messages/index'})
  await wait(`document.querySelector('.inbox-panel > .assistant-pin:first-child')`,'pin')
  await clickElement(`document.querySelector('.assistant-pin')`)
  await wait(`document.querySelector('.compose input') && document.body.innerText.includes('欢迎')`,'assistant')
  assert.equal(await evaluate(`document.querySelector('.thread').textContent.includes(${JSON.stringify(welcome)})`),true)
  assert.equal(await evaluate(`window.assistantXss === true || document.querySelector('.thread img[src="x"]') !== null`),false)
  await fill('.compose input','你好');await click('发送');await wait(`document.body.innerText.includes('retry')`,'failure');await click('发送')
  await wait(`document.querySelector('.answer')?.innerText === '你好'`,'首段在回答结束前显示')
  assert.equal(await evaluate(`Array.from(document.querySelectorAll('uni-button')).some(button=>button.textContent.trim()==='回答中')`),true)
  finishAnswer()
  await wait(`document.querySelector('.answer')?.innerText.includes('你好\\nOK')`,'stream')
  assert.equal(runtimeErrors,0)
  console.log('PASS H5 renders first chunk before completion, appends later content and reports failures; runtime errors 0')
  server.close()
  await send('Browser.close',{},null)
} finally { socket?.close(); chrome.kill() }
