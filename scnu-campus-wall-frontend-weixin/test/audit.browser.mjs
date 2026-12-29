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
  const wait = async (expression, description, ready = () => true) => {
    const deadline = Date.now() + 20000
    while (Date.now() < deadline) {
      if (ready() && await evaluate(expression)) return
      await new Promise(accept => setTimeout(accept, 100))
    }
    const failureShot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'failure.png'), Buffer.from(failureShot.data, 'base64'))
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
  let uploads = 0
  let submission, profileUpdate
  let resumeUpload, resumePublish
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
    if (url.pathname.endsWith('/media') && request.method === 'POST') {
      const number = ++uploads
      if (number === 2) await new Promise(resolve => { resumeUpload = resolve })
      body = number === 2 ? {} : { url: '/api/v1/media/photo-' + number }
    }
    if (url.pathname.endsWith('/posts/browser-post')) body={id:'browser-post',authorId:'other',author:'同学',avatar:'',authorVerified:false,category:'life',categoryLabel:'分享生活',content:'已公开测试帖子',images:[],likes:0,comments:0,liked:false,favorited:false,pinned:false,createdAt:'2026-12-02T00:00:00Z',views:1}
    if (url.pathname.endsWith('/comments') && request.method==='POST') body={id:'comment-audit',status:process.env.AUDIT_TEST_STATUS || 'WAITING',reason:'',resourceId:null}
    if (url.pathname.endsWith('/categories')) body = [{code:'life',label:'分享生活',publishable:true}]
    if (url.pathname.endsWith('/me') && request.method === 'PUT') profileUpdate = JSON.parse(request.postData)
    if (url.pathname.endsWith('/me')) body = request.method === 'GET'
      ? {id:'user',nickname:'旧昵称',avatar:'',verification:'unverified',role:'student'}
      : {id:'profile-audit',status:process.env.AUDIT_TEST_STATUS || 'WAITING',reason:'',resourceId:null}
    if (url.pathname.endsWith('/posts') && request.method === 'POST') {
      submission = JSON.parse(request.postData)
      if (rejected) await new Promise(resolve => { resumePublish = resolve })
      body = {id:'post-audit',status:rejected?'REJECTED':'PENDING',reason:rejected?'测试拒绝原因':'',resourceId:null}
    }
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
  await wait(`performance.getEntriesByType('navigation')[0]?.type === 'reload' && document.querySelector('textarea') !== null && document.body.textContent.includes('分享生活')`, '发布页分类和登录态')
  const writing = `document.querySelector('.mascot img')?.src.endsWith('/mascot-write.svg')`
  const disabled = `document.querySelector('.submit').hasAttribute('disabled')`
  await fill('textarea', '   ')
  await wait(`${writing} && ${disabled} && document.body.textContent.includes('3 / 2000')`, '空白正文禁发，字数同步更新')
  await fill('textarea','浏览器待审测试')
  await wait(`!${disabled}`, '允许发布纯文字帖')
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
  await wait(`document.querySelector('textarea') && document.body.textContent.includes('分享生活')`, '重新发布')
  await fill('textarea','拒绝后保留的内容')
  await send('Page.setInterceptFileChooserDialog', { enabled: true })
  const chooseImage = async (name, selector = '.add') => {
    await clickElement(`document.querySelector('${selector}')`)
    await evaluate(`(async () => {
      const input = document.querySelector('input[type=file]')
      const files = new DataTransfer()
      const blob = await new Promise(resolve => document.createElement('canvas').toBlob(resolve))
      files.items.add(new File([blob], ${JSON.stringify(name)}, { type: 'image/png' }))
      input.files = files.files
      input.dispatchEvent(new Event('change', { bubbles: true }))
    })()`)
  }
  await evaluate(`(() => {
    const inspect = uni.getImageInfo
    uni.getImageInfo = options => {
      uni.getImageInfo = inspect
      window.resumeInspection = () => inspect(options)
    }
  })()`)
  await chooseImage('a.png')
  await wait(`window.resumeInspection && ${disabled} && document.querySelector('.add').hasAttribute('disabled')`, '选图校验中不可抢发或重复选图')
  await evaluate('window.resumeInspection()')
  await wait(`document.querySelector('.image-cell') && !${disabled}`, '第一张图上传完成')
  await chooseImage('b.png')
  await wait(`${disabled} && ${writing} && document.body.textContent.includes('上传中')`, '上传中禁止提交', () => !!resumeUpload)
  resumeUpload()
  await wait(`${disabled} && document.body.textContent.includes('1 张上传失败') && document.body.textContent.includes('点击重试')`, '单张上传失败时原位重试')
  await click('点击重试')
  await wait(`!${disabled} && !document.querySelector('.upload-status') && ${writing}`, '上传完成后保留写字角色，移除配图遮罩')
  assert.equal(uploads, 3, '只重传失败的那张图片')
  await tap(`document.querySelector('.submit')`)
  await wait(`${disabled} && document.querySelector('.mascot img')?.src.endsWith('/mascot-fly.svg') && document.body.textContent.includes('发布中')`, '提交时放飞纸飞机并禁用发布', () => !!resumePublish)
  assert.deepEqual(submission.images, ['/api/v1/media/photo-1', '/api/v1/media/photo-3'])
  resumePublish()
  await wait(`document.body.textContent.includes('测试拒绝原因')`, '拒绝提示')
  await wait(`${writing} && !${disabled} && document.querySelectorAll('.image-cell').length === 2`, '驳回后恢复编辑并保留配图')
  assert.equal(await evaluate(`document.querySelector('textarea').value`),'拒绝后保留的内容')
  await send('Page.navigate',{url:origin+'/#/pages/profile/index'})
  await wait(`document.querySelector('.nickname input, input.nickname') !== null`, '资料表单')
  const beforeAvatar = uploads
  await tap(`document.querySelector('.change-avatar')`)
  await wait(`document.querySelectorAll('.avatar-grid .option').length === 9`, '九款猫头像')
  await tap(`document.querySelectorAll('.avatar-grid .option')[4]`)
  await wait(`document.querySelector('.avatar-preview')?.textContent.includes('星夜')`, '选中后更新预览')
  await tap(`document.querySelector('.picker-actions .sky-secondary')`)
  assert.ok(await evaluate(`document.querySelector('.save').hasAttribute('disabled')`), '取消不修改当前头像')
  await tap(`document.querySelector('.change-avatar')`)
  await chooseImage('local.png', '.album')
  await wait(`!!document.querySelector('.album.chosen')`, '相册图片可预览')
  await tap(`document.querySelector('.apply')`)
  await wait(`document.querySelector('.portrait .avatar img')?.src.startsWith('blob:')`, '确认后回填本地图片')
  await tap(`document.querySelector('.change-avatar')`)
  await tap(`document.querySelectorAll('.avatar-grid .option')[4]`)
  await tap(`document.querySelector('.apply')`)
  await wait(`document.querySelector('.portrait .avatar img')?.src.endsWith('/05.png')`, '可改用猫头像')
  assert.equal(uploads, beforeAvatar, '保存前不上传')
  await fill('.nickname input, input.nickname','新昵称')
  await tap(`document.querySelector('.save')`)
  await wait(`document.querySelector('.mine') !== null`, '资料待审返回个人中心')
  assert.equal(uploads, beforeAvatar + 1, '只上传最终确认的头像')
  assert.deepEqual(profileUpdate, { nickname: '新昵称', avatar: '/api/v1/media/photo-' + uploads })
  await wait(`document.querySelector('.mine .avatar img')?.src.endsWith('/01.png')`, '待审期间仍展示已生效头像')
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
