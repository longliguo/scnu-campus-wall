import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/theme-browser')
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

  let failFeed = false
  let emptyFeed = false
  let pagesRequested = 0
  const post = { id: 'theme-post', authorId: 'theme-author', author: '华师同学', authorVerified: true,
    avatar: '', category: 'daily', categoryLabel: '校园日常', content: '在南海校园，分享课后散步与图书馆里的日常。',
    images: [], contactType: '', contactAccount: '', pinned: true, createdAt: new Date().toISOString(),
    views: 128, likes: 12, comments: 3, liked: true, favorited: false }
  await send('Fetch.enable', { patterns: [{ urlPattern: '*/api/v1/*' }] })
  socket.addEventListener('message', async event => {
    const eventMessage = JSON.parse(event.data)
    if (eventMessage.method !== 'Fetch.requestPaused') return
    const { requestId, request } = eventMessage.params
    const url = new URL(request.url)
    let body = { items: [], hasMore: false, nextCursor: null }
    let responseCode = 200
    if (url.pathname.endsWith('/categories')) body = [
      { code: 'daily', label: '校园日常', publishable: true },
      { code: 'study', label: '学习交流', publishable: true },
    ]
    if (url.pathname.endsWith('/posts/hot')) body = { items: [post], hasMore: false, nextCursor: null }
    if (url.pathname.endsWith('/posts')) {
      pagesRequested++
      body = { items: emptyFeed ? [] : [post], hasMore: false, nextCursor: null }
      if (failFeed) { responseCode = 503; body = { message: '测试服务暂不可用' } }
    }
    if (url.pathname.endsWith('/posts/theme-post') || url.pathname.endsWith('/report-target')) body = post
    if (url.pathname.endsWith('/me')) body = { id: 'theme-author', nickname: '华师同学', avatar: '', verification: 'unverified', role: 'student' }
    if (url.pathname.endsWith('/unread-count')) body = { count: 0 }
    await send('Fetch.fulfillRequest', { requestId, responseCode,
      responseHeaders: [{ name: 'Content-Type', value: 'application/json' }],
      body: Buffer.from(JSON.stringify(body)).toString('base64') })
  })
  const origin = process.env.THEME_TEST_URL || 'http://127.0.0.1:5183'
  const assetsLoaded = () => wait(`Array.from(document.querySelectorAll('img')).every(img => img.complete && img.naturalWidth > 0)`, '全部插画与图标加载')
  const screenshot = async name => {
    await assetsLoaded()
    await writeFile(resolve(log, name + '.png'), Buffer.from((await send('Page.captureScreenshot', { format: 'png' })).data, 'base64'))
  }
  for (const width of [320, 390, 520]) {
    await send('Emulation.setDeviceMetricsOverride', { width, height: 844, deviceScaleFactor: 1, mobile: true })
    await send('Page.navigate', { url: origin + '/#/pages/campus/index' })
    await wait(`document.querySelector('.post-card') !== null`, '校园首页帖子渲染')
    await assetsLoaded()
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.brand')).color`), 'rgb(22, 59, 101)')
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.filter.current')).color`), 'rgb(0, 90, 156)')
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.post-card')).backgroundColor`), 'rgb(255, 255, 255)')
    assert.equal(await evaluate(`document.documentElement.scrollWidth <= window.innerWidth`), true, '页面不能横向溢出')
    assert.equal(await evaluate(`document.querySelector('.campus-banner') === null`), true, '首页不应有占高度的宣传横幅')
    assert.equal(await evaluate(`document.querySelector('.campus-header').offsetHeight === document.querySelector('.heading').offsetHeight`), true, '装饰不能增加首页头部高度')
    assert.equal(await evaluate(`(() => { const style=getComputedStyle(document.querySelector('.campus-landmark')); return style.position === 'absolute' && style.pointerEvents === 'none' && Number(style.opacity) === 0.16; })()`), true, '背景插画应淡化且不拦截点击')
    for (const label of ['全部', '校园日常', '学习交流']) {
      await clickElement(`Array.from(document.querySelectorAll('.filter')).find(x => x.textContent === ${JSON.stringify(label)})`)
      await wait(`document.querySelector('.filter.current')?.textContent === ${JSON.stringify(label)}`, '分类选中反馈')
      assert.equal(await evaluate(`(() => { const style=getComputedStyle(document.querySelector('.filter.current')); return style.boxShadow === 'none' && style.borderLeftWidth === '0px' && style.borderRightWidth === '0px' && style.borderBottomColor === 'rgb(0, 90, 156)'; })()`), true, '分类只显示底部选中线，不能出现竖向边框或阴影')
    }
    await clickElement(`document.querySelector('.filter')`)
    await wait(`document.querySelector('.post-card') !== null`, '分类数据加载')
    await screenshot('campus-' + width)
  }
  const before = pagesRequested
  await clickElement(`Array.from(document.querySelectorAll('.filter')).find(x => x.textContent === '学习交流')`)
  await wait(`document.querySelector('.filter.current')?.textContent === '学习交流'`, '分类选中态')
  await wait(`document.querySelector('.post-card') !== null`, '分类帖子渲染')
  assert.ok(pagesRequested > before, '分类切换应重新请求')
  await clickElement(`document.querySelector('.search')`)
  await wait(`document.querySelector('.discover') !== null`, '首页搜索入口')
  await screenshot('discover')
  await fill('input', '图书馆')
  await clickElement(`document.querySelector('.search-action')`)
  await wait(`document.querySelector('.result .post-card') !== null`, '搜索结果渲染')
  await clickElement(`document.querySelector('[aria-label="消息"]')`)
  await wait(`document.querySelector('.inbox') !== null`, '消息导航')
  await screenshot('messages')
  await clickElement(`document.querySelector('[aria-label="我的"]')`)
  await wait(`document.querySelector('.mine') !== null`, '个人中心导航')
  await screenshot('mine')
  await clickElement(`document.querySelector('.edit')`)
  await wait(`document.querySelector('.login-sheet') !== null`, '登录面板')
  await screenshot('login')
  await click('关闭')
  emptyFeed = true
  await send('Page.navigate', { url: origin + '/?theme=empty#/pages/campus/index' })
  await wait(`document.querySelector('.feed-empty') !== null`, '空列表反馈')
  await screenshot('empty')
  failFeed = true
  await send('Page.reload')
  await wait(`document.querySelector('.state .link') !== null`, '请求失败反馈')
  await screenshot('error')
  failFeed = false
  emptyFeed = false
  await clickElement(`document.querySelector('.state .link')`)
  await wait(`document.querySelector('.post-card') !== null`, '重试恢复帖子列表')
  await evaluate(`uni.setStorageSync('campus-wall-session', 'browser-fixture')`)
  for (const [route, selector] of [
    ['post/index?id=theme-post', '.post-section'],
    ['publish/index?category=daily', '.post-draft'],
    ['verification/index', '.wizard'],
    ['report/index?id=theme-post', '.report-card'],
    ['inbox/index?type=comment', '.wall-page'],
  ]) {
    await send('Page.navigate', { url: origin + '/?theme=' + encodeURIComponent(route) + '#/pages/' + route })
    await wait(`document.querySelector(${JSON.stringify(selector)}) !== null`, route + ' 页面渲染')
    await screenshot(route.split('/')[0])
  }
  assert.equal(runtimeErrors, 0, '运行时错误')
  console.log('华师主题浏览器验证通过：320/390/520px 首页、卡片和图标加载、分类、搜索、消息、个人中心、登录弹层、空列表、失败反馈；运行时错误 0')
  await send('Browser.close', {}, null)
} finally {
  socket?.close()
  chrome.kill()
}
