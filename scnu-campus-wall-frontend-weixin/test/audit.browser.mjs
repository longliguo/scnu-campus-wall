import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/audit-weixin-browser')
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
  await send('Emulation.setDeviceMetricsOverride', { width: 375, height: 812, deviceScaleFactor: 1, mobile: true })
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

  let rejected = false
  let authenticatedImage = false
  await send('Fetch.enable', { patterns: [{ urlPattern: '*/api/v1/*' }] })
  socket.addEventListener('message', async event => {
    const packet = JSON.parse(event.data)
    if (packet.method !== 'Fetch.requestPaused') return
    const { requestId, request } = packet.params
    const url = new URL(request.url)
    if (url.pathname.includes('/media/')) {
      authenticatedImage = Object.entries(request.headers).some(([key,value])=>key.toLowerCase()==='authorization' && value==='Bearer browser-fixture')
      await send('Fetch.fulfillRequest',{requestId,responseCode:200,responseHeaders:[{name:'Content-Type',value:'image/png'}],body:'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/X7sAAAAASUVORK5CYII='})
      return
    }
    let body = { items: [], hasMore: false, nextCursor: null }
    if (url.pathname.endsWith('/posts/browser-post')) body={id:'browser-post',authorId:'other',author:'同学',avatar:'',authorVerified:false,category:'life',categoryLabel:'分享生活',content:'已公开测试帖子',images:[],likes:0,comments:0,liked:false,favorited:false,pinned:false,createdAt:'2026-12-02T00:00:00Z',views:1}
    if (url.pathname.endsWith('/comments') && request.method==='POST') body={id:'comment-audit',status:process.env.AUDIT_TEST_STATUS || 'WAITING',reason:'',resourceId:null}
    if (url.pathname.endsWith('/categories')) body = [{code:'life',label:'分享生活',publishable:true}]
    if (url.pathname.endsWith('/me')) body = request.method === 'GET'
      ? {id:'user',nickname:'旧昵称',avatar:'',verification:'unverified',role:'student'}
      : {id:'profile-audit',status:process.env.AUDIT_TEST_STATUS || 'WAITING',reason:'',resourceId:null}
    if (url.pathname.endsWith('/posts') && request.method === 'POST') body = {id:'post-audit',status:rejected?'REJECTED':'PENDING',reason:rejected?'测试拒绝原因':'',resourceId:null}
    if (url.pathname.endsWith('/me/post-records')) {
      const page = Number(url.searchParams.get('page') || '1')
      const rows = Array.from({length:21},(_,i)=>({
        post:{id:'audit-'+i,authorId:'user',author:'同学',avatar:'',authorVerified:false,
          category:'life',categoryLabel:'分享生活',content:'审核记录'+i,
          images:i===0?['/api/v1/media/11111111-1111-4111-8111-111111111111']:[],
          contactType:'',contactAccount:'',pinned:false,createdAt:'2026-12-02T00:00:00Z',
          views:0,likes:0,comments:0,liked:false,favorited:false},
        status:i===1?'REJECTED':i===2?'APPROVED':i===3?'ERROR':'PENDING',reason:i===1?'疑似站外引流、疑似广告引流':'内容安全审核不可用，内部处理超时'
      }))
      body={items:rows.slice((page-1)*20,page*20),hasMore:page===1,nextCursor:null}
    }
    await send('Fetch.fulfillRequest', { requestId, responseCode:200,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(JSON.stringify(body)).toString('base64') })
  })
  const origin = process.env.TEST_ORIGIN || 'http://127.0.0.1:5183'
  const tap = expression => evaluate(`(${expression}).click()`)
  await send('Page.navigate',{url:origin+'/#/pages/publish/index?category=life'})
  await wait(`document.querySelector('textarea') !== null`, '发布表单')
  await evaluate(`uni.setStorageSync('campus-wall-session','browser-fixture')`)
  await send('Page.reload')
  await wait(`document.querySelector('textarea') !== null && document.body.textContent.includes('分享生活')`, '发布页分类和登录态')
  await fill('textarea','浏览器待审测试')
  await tap(`document.querySelector('.submit')`)
  await wait(`location.hash.includes('/pages/activity/index') && document.querySelectorAll('.post-card').length===20`, '待审提交进入我发布的')
  assert.equal(await evaluate(`document.querySelectorAll('.audit-status').length`),20)
  await wait(`document.querySelector('.audit-image') !== null`, '待审图片认证下载展示')
  assert.ok(authenticatedImage, '待审图片下载携带认证头')
  await tap(`document.querySelectorAll('.audit-status')[1]`)
  await wait(`document.querySelector('.audit-reason')?.textContent === '疑似站外引流、疑似广告引流'`, '统一列表展示未通过原因')
  await writeFile(resolve(log,'audit-label-reason.png'),Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))
  await click('知道了')
  await tap(`document.querySelectorAll('.audit-status')[3]`)
  await wait(`document.querySelector('.audit-reason')?.textContent === '审核暂时异常，请稍后查看。'`, '异常不展示内部原因')
  await click('知道了')
  await tap(`document.querySelectorAll('.audit-status')[0]`)
  await wait(`document.querySelector('.audit-reason')?.textContent === '帖子等待人工审核，请耐心等待。'`, '待审不展示内部原因')
  await click('知道了')
  await click('加载更多')
  await wait(`document.querySelectorAll('.post-card').length===21`, '本人帖子末页')
  rejected=true
  await send('Page.navigate',{url:origin+'/#/pages/publish/index?category=life'})
  await wait(`document.querySelector('textarea') !== null`, '重新发布')
  await fill('textarea','拒绝后保留的内容')
  await tap(`document.querySelector('.submit')`)
  await wait(`document.body.textContent.includes('测试拒绝原因')`, '拒绝提示')
  assert.equal(await evaluate(`document.querySelector('textarea').value`),'拒绝后保留的内容')
  await send('Page.navigate',{url:origin+'/#/pages/profile/index'})
  await wait(`document.querySelector('.nickname input, input.nickname') !== null`, '资料表单')
  await fill('.nickname input, input.nickname','新昵称')
  await tap(`document.querySelector('.save')`)
  await wait(`document.querySelector('.mine') !== null`, '资料待审返回个人中心')
  assert.equal(await evaluate(`Array.from(document.querySelectorAll('button, uni-button')).some(button => button.textContent.trim()==='我的审核')`),false)
  await tap(`document.querySelectorAll('.record')[0]`)
  await wait(`document.querySelectorAll('.post-card').length===20`, '个人中心帖子入口进入统一列表')
  await send('Page.navigate',{url:origin+'/#/pages/post/index?id=browser-post'})
  await wait(`document.querySelector('.compose-input') !== null`, '帖子详情评论入口')
  await tap(`document.querySelector('.compose-input')`)
  await wait(`document.querySelector('.comment-dialog textarea') !== null`, '评论弹窗')
  await fill('.comment-dialog textarea','等待人工审核的评论')
  await tap(`document.querySelector('.send-comment')`)
  await wait(`!document.querySelector('.comment-dialog') && document.body.textContent.includes('评论已提交，等待审核')`, '评论待审不冒充已公开')
  assert.equal(await evaluate(`document.querySelectorAll('.comment-row').length`),0)
  assert.equal(runtimeErrors,0)
  await writeFile(resolve(log,'own-posts-flow.png'),Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))
  console.log('PASS：H5待审投稿进入我发布的、拒绝保留输入、资料待审回个人中心、无独立审核入口、状态原因和分页；运行时错误0（模拟接口）')
  await send('Browser.close',{},null)
} finally {socket?.close();chrome.kill()}
