import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/post-audit-browser')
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

  let failPage = false
  let firstEmpty = false
  let detailRequests = 0
  await send('Fetch.enable', { patterns: [{ urlPattern: '*/api/v1/*' }] })
  socket.addEventListener('message', async event => {
    const packet = JSON.parse(event.data)
    if (packet.method !== 'Fetch.requestPaused') return
    const { requestId, request } = packet.params
    const url = new URL(request.url)
    let body = { items: [], hasMore: false }
    let responseCode = 200
    if (url.pathname.endsWith('/me/post-records')) {
      const page = Number(url.searchParams.get('page') || '1')
      if (failPage && page === 2) { failPage = false; responseCode = 503 }
      const statuses = ['APPROVED', 'PENDING', 'REJECTED', 'WAITING', 'PROCESSING', 'ERROR']
      const rows = Array.from({length:21}, (_,i) => ({
        post: {id:'post-'+i,authorId:'me',author:'南海同学',avatar:'',authorVerified:true,
          category:'life',categoryLabel:i===2?'这是一个较长的分类名称用于检查审核图标和分类展示是否互相挤占':'分享生活',content:'测试帖子 '+i,images:[],
          contactType:'',contactAccount:'',pinned:false,createdAt:'2026-12-03T00:00:00Z',views:0,likes:0,comments:0,liked:false,favorited:false},
        status:statuses[i%6], reason:i%3===2?'请勿发布广告。'.repeat(60):''
      }))
      body = {items:firstEmpty?[]:rows.slice((page-1)*20,page*20),hasMore:!firstEmpty && page===1}
    }
    if (/\/posts\/post-/.test(url.pathname)) detailRequests++
    await send('Fetch.fulfillRequest',{requestId,responseCode,responseHeaders:[{name:'Content-Type',value:'application/json'}],body:Buffer.from(JSON.stringify(body)).toString('base64')})
  })
  const origin = process.env.TEST_ORIGIN || 'http://127.0.0.1:5183'
  const navigate = path => send('Page.navigate', {url:origin+'/#'+path})
  const tap = expression => evaluate(`(${expression}).click()`)
  await navigate('/pages/activity/index?kind=posts')
  await wait(`document.querySelectorAll('.post-card').length===20`, '本人所有状态帖子首屏')
  assert.equal(await evaluate(`document.querySelectorAll('.audit-status').length`),20)
  assert.equal(await evaluate(`document.querySelector('.activity-tabs')`),null)
  assert.equal(await evaluate(`Array.from(document.querySelectorAll('.audit-status')).every(el => !el.textContent.trim())`),true)
  assert.equal(await evaluate(`document.querySelectorAll('.counts').length`),20)
  assert.equal(await evaluate(`document.documentElement.scrollWidth <= window.innerWidth`),true)
  assert.ok(await evaluate(`(() => { const card = document.querySelectorAll('.post-card')[2]; return card.querySelector('.wall-tag').getBoundingClientRect().right <= card.querySelector('.counts').getBoundingClientRect().left })()`), '长分类不得挤占互动计数')
  const cardShot = await send('Page.captureScreenshot', {format:'png'})
  await writeFile(resolve(log,'cards.png'),Buffer.from(cardShot.data,'base64'))
  for (const [index,label] of [[0,'已通过'],[1,'待人工审核'],[2,'未通过'],[3,'待审核'],[4,'审核中'],[5,'审核异常']]) {
    await tap(`document.querySelectorAll('.audit-status')[${index}]`)
    await wait(`document.querySelector('.sheet-title')?.textContent.includes(${JSON.stringify(label)})`, label+'状态弹层')
    if(index===2) {
      assert.ok(await evaluate(`document.querySelector('.audit-reason').textContent.includes('请勿发布广告')`))
      assert.ok(await evaluate(`(() => { const el = document.querySelector('.audit-reason'); el.scrollTop = 50; return el.scrollTop > 0 })()`), '长原因可滚动')
      assert.equal(await evaluate(`document.querySelectorAll('.submission-edit, .image-retry').length`),0)
      await writeFile(resolve(log,'reason.png'),Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))
    }
    await click('知道了')
    await wait(`!document.querySelector('.sheet-mask')`, '关闭弹层')
  }
  assert.equal(detailRequests,0,'状态图标不能触发帖子详情请求')
  await tap(`document.querySelectorAll('.post-card')[1]`)
  await wait(`document.querySelector('.sheet-title')?.textContent.includes('待人工审核')`, '待审正文不打开不存在的公开详情')
  await click('知道了')
  failPage = true
  await click('加载更多')
  await wait(`document.body.textContent.includes('加载失败')`, '下一页错误反馈')
  assert.equal(await evaluate(`document.querySelectorAll('.post-card').length`),20)
  await click('重试')
  await wait(`document.querySelectorAll('.post-card').length===21`, '末页追加')
  assert.equal(await evaluate(`document.querySelectorAll('.audit-status').length`),21)
  firstEmpty = true
  await send('Page.reload')
  await wait(`document.body.textContent.includes('还没有发布帖子')`, '空列表')
  await navigate('/pages/activity/index?kind=favorites')
  await send('Page.reload')
  await wait(`document.body.textContent.includes('您暂时还没有收藏帖子')`, '收藏原样保留')
  assert.equal(await evaluate(`document.querySelectorAll('.audit-status').length`),0)
  assert.equal(runtimeErrors,0)
  console.log('PASS：375px移动端审核图标、六种状态弹层、原因、事件隔离、分页错误恢复、末页和空态；运行时错误0（模拟接口）')
  await send('Browser.close',{},null)
} finally {socket?.close();chrome.kill()}
