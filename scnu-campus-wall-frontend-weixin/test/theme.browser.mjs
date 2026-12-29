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
    if (message.method === 'Runtime.exceptionThrown' || (message.method === 'Runtime.consoleAPICalled' && message.params.type === 'error')) runtimeErrors++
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
  let pagesRequested = 0
  const post = { id: 'theme-post', authorId: 'theme-author', author: '华师同学', authorVerified: true,
    avatar: '', category: 'life', categoryLabel: '分享生活', content: '在南海校园，分享课后散步与图书馆里的日常。',
    images: [], contactType: '', contactAccount: '', pinned: true, createdAt: new Date().toISOString(),
    views: 128, likes: 12, comments: 3, liked: true, favorited: false }
  let feedItems = [post]
  let detailPost = post
  let comments = []
  let hotItems = [{ ...post, content: '图书馆晚霞\n\n' + post.content }]
  let nextItems = []
  let heldImage
  await send('Fetch.enable', { patterns: [{ urlPattern: '*/api/v1/*' }] })
  socket.addEventListener('message', async event => {
    const eventMessage = JSON.parse(event.data)
    if (eventMessage.method !== 'Fetch.requestPaused') return
    const { requestId, request } = eventMessage.params
    const url = new URL(request.url)
    if (url.pathname.endsWith('/test-photo')) { heldImage = requestId; return }
    let body = { items: [], hasMore: false, nextCursor: null }
    let responseCode = 200
    if (url.pathname.endsWith('/categories')) body = [
      ...[['used', '二手闲置'], ['help', '打听求助'], ['life', '分享生活'], ['talk', '吐槽爆料'],
        ['social', '恋爱社交'], ['group', '拼车拼单'], ['feature', '校花校草']]
        .map(([code, label]) => ({ code, label, publishable: code !== 'feature' })),
      { code: 'study', label: '学习交流', publishable: true },
    ]
    if (url.pathname.endsWith('/posts/hot')) body = { items: hotItems, hasMore: false, nextCursor: null }
    if (url.pathname.endsWith('/posts')) {
      pagesRequested++
      const second = url.searchParams.get('page') === '2'
      if (second) await new Promise(resolve => setTimeout(resolve, 400))
      body = { items: second ? nextItems : feedItems, hasMore: !second && nextItems.length > 0, nextCursor: null }
      if (failFeed) { responseCode = 503; body = { message: '测试服务暂不可用' } }
    }
    if (url.pathname.endsWith('/posts/theme-post')) body = detailPost
    if (url.pathname.endsWith('/report-target')) body = post
    if (url.pathname.endsWith('/posts/theme-post/comments')) {
      body.items = url.searchParams.get('sort') === 'time' ? [...comments].reverse() : comments
    }
    if (url.pathname.endsWith('/posts/theme-post/favorite')) body = { favorited: JSON.parse(request.postData).active }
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
  for (const [width, height] of [[844, 390], [320, 844], [390, 844], [520, 844]]) {
    await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: true })
    await send('Page.navigate', { url: origin + '/#/pages/campus/index' })
    await wait(`document.querySelector('.post-card') !== null`, '校园首页帖子渲染')
    await assetsLoaded()
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.brand')).color`), 'rgb(255, 255, 255)')
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.filter.current')).color`), 'rgb(255, 255, 255)')
    assert.ok(await evaluate(`getComputedStyle(document.querySelector('.campus-card.pinned')).backgroundImage.includes('linear-gradient')`))
    await wait(`document.querySelector('.wall-tag img')?.src.endsWith('/campus/life.svg')`, '分类图标与分类栏一致')
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.post-sky')).pointerEvents`), 'none', '装饰不拦截点击')
    assert.ok(await evaluate(`(() => {
      const rect = selector => document.querySelector(selector).getBoundingClientRect()
      return rect('.verified-mark').right <= rect('.post-pin').left && rect('.post-pin').right < rect('.post-card').right &&
        rect('.verified-mark').height < 20 && rect('.post-pin').height < 30 && rect('.plus').width === 47
    })()`), '校园认证和置顶同时展示且互不遮挡，发布按钮保持 47px')
    assert.equal(await evaluate(`document.documentElement.scrollWidth <= window.innerWidth`), true, '页面不能横向溢出')
    assert.ok(await evaluate(`(() => {
      const copy = document.querySelector('.hot-copy')
      const line = parseFloat(getComputedStyle(copy).lineHeight)
      return Math.abs(copy.getBoundingClientRect().height - line) < 1 && line <= document.querySelector('.ticker').clientHeight
    })()`), '热榜只显示一行，文字不被上下裁切')
    assert.ok(await evaluate(`(() => {
      const rect = selector => document.querySelector(selector).getBoundingClientRect()
      const body = rect('.post-preview')
      return Math.abs(body.left - rect('.post-card .avatar').left) < 1 && body.bottom <= rect('.nav').top
    })()`), '正文与头像左对齐，首帖短文不被底栏遮挡')
    assert.equal(await evaluate(`document.querySelector('.campus-banner') === null`), true, '首页不应有占高度的宣传横幅')
    assert.ok(await evaluate(`(() => {
      const rect = selector => document.querySelector(selector).getBoundingClientRect()
      const search = rect('.search'), header = rect('.campus-header')
      return header.height === 88 && search.height === 39 && Math.abs(search.width - header.width + 24) < 1 &&
        rect('.brand').bottom <= search.top && rect('.brand').right < rect('.girl').left &&
        rect('.hands').top < search.top && rect('.hands').bottom > search.top && rect('.post-card').top <= 189
    })()`), '搜索独占一行，角色搭在搜索框上，插画不挤占首帖高度')
    assert.ok(await evaluate(`(() => {
      const scenery = getComputedStyle(document.querySelector('.campus-scenery'))
      return scenery.position === 'absolute' && Number(scenery.opacity) === .6 &&
        ['.campus-sky', '.mascot', '.campus-scenery'].every(s => getComputedStyle(document.querySelector(s)).pointerEvents === 'none')
    })()`), '单条文字帖显示校园底景，插画不能拦截点击')
    for (const label of ['全部', '分享生活', '学习交流']) {
      await clickElement(`Array.from(document.querySelectorAll('.filter')).find(x => x.textContent === ${JSON.stringify(label)})`)
      await wait(`document.querySelector('.filter.current')?.textContent === ${JSON.stringify(label)}`, '分类选中反馈')
      assert.ok(await evaluate(`(() => {
        const button = document.querySelector('.filter.current'), chip = button.querySelector('.filter-label')
        return button.offsetHeight >= 44 && chip.offsetHeight === 32 && getComputedStyle(chip).backgroundImage.includes('linear-gradient') &&
          button.querySelector('.spark') && document.querySelectorAll('.spark').length === 1
      })()`), '分类选中态为蓝色渐变和一颗星，点击区域至少 44px')
    }
    await clickElement(`document.querySelector('.filter')`)
    await wait(`document.querySelector('.post-card') !== null`, '分类数据加载')
    await screenshot('campus-' + width)
  }
  await send('Emulation.setDeviceMetricsOverride', { width: 520, height: 844, deviceScaleFactor: 1, mobile: false })
  const transform = `getComputedStyle(document.querySelector('.campus-card')).transform`
  const planeX = (card = '.pinned') => `(() => {
    const plane = document.querySelector('${card} .plane').getBoundingClientRect()
    return plane.left + plane.width / 2
  })()`
  const start = await evaluate(planeX())
  await send('Input.dispatchMouseEvent', { type: 'mouseMoved', x: 130, y: 240 })
  await wait(`${transform} === 'matrix(1, 0, 0, 1, 0, -4)'`, '鼠标悬停卡片上移 4px')
  await wait(`${planeX()} > ${start + 249}`, '宽屏纸飞机飞到右端')
  await send('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] })
  await wait(`${transform} === 'none' && Math.abs(${planeX()} - ${start}) < 1 &&
    document.querySelector('.campus-card').getAnimations({subtree:true}).length === 0`, '减少动态效果时，卡片、飞机和星光都静止')
  await send('Input.dispatchMouseEvent', { type: 'mouseMoved', x: 1, y: 1 })
  await send('Emulation.setEmulatedMedia', { features: [] })
  await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: true })
  await send('Emulation.setTouchEmulationEnabled', { enabled: true })
  await send('Input.dispatchMouseEvent', { type: 'mouseMoved', x: 130, y: 240 })
  await wait(`Math.abs(${planeX()} - ${start + 120}) < 1 &&
    document.querySelector('.plane').getBoundingClientRect().top > document.querySelector('.post-pin').getBoundingClientRect().bottom`,
    '手机模拟下鼠标悬停飞行 120px，避开置顶签')
  await send('Input.dispatchMouseEvent', { type: 'mouseMoved', x: 1, y: 1 })
  const atRest = `${transform} === 'none' && Math.abs(${planeX()} - ${start}) < 1`
  await wait(atRest, '移出后飞机回到起点')
  await send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x: 130, y: 240 }] })
  await wait(`${transform}.includes('0.983') && ${planeX()} > ${start + 116}`, '按住帖子轻微缩小，触屏也能看到飞行')
  await send('Input.dispatchTouchEvent', { type: 'touchCancel', touchPoints: [] })
  await wait(atRest, '取消触控后恢复原尺寸和起点')
  await send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x: 130, y: 240 }] })
  await wait(`${transform}.includes('0.983')`, '重新按住帖子')
  await send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [{ x: 130, y: 180 }] })
  await wait(atRest, '滑动途中收起动效')
  await send('Input.dispatchTouchEvent', { type: 'touchCancel', touchPoints: [] })
  await send('Emulation.setTouchEmulationEnabled', { enabled: false })
  await send('Emulation.setDeviceMetricsOverride', { width: 520, height: 844, deviceScaleFactor: 1, mobile: true })
  const before = pagesRequested
  await clickElement(`Array.from(document.querySelectorAll('.filter')).find(x => x.textContent === '学习交流')`)
  await wait(`document.querySelector('.filter.current')?.textContent === '学习交流'`, '分类选中态')
  await wait(`document.querySelector('.post-card') !== null`, '分类帖子渲染')
  assert.ok(pagesRequested > before, '分类切换应重新请求')
  await clickElement(`document.querySelector('[aria-label="发现"]')`)
  await wait(`document.querySelector('.discover .rank-row')`, '从底栏切到发现')
  const searching = `document.activeElement === document.querySelector('.search-input input')`
  assert.equal(await evaluate(searching), false, '底栏进入不自动聚焦')
  assert.ok(await evaluate(`!document.querySelector('.history') && document.querySelector('.hot-list').textContent.includes('浏览量')`),
    '没有历史时，热榜紧接搜索框')
  assert.ok(await evaluate(`(() => {
    const excerpt = document.querySelector('.rank-row .excerpt')
    return excerpt.textContent.startsWith('图书馆晚霞 在南海校园') &&
      Math.abs(excerpt.getBoundingClientRect().height - parseFloat(getComputedStyle(excerpt).lineHeight)) < 1
  })()`), '含空行的热榜摘要仍只占一行')
  await clickElement(`document.querySelector('[aria-label="校园"]')`)
  await wait(`(() => {
    const current = document.querySelector('.filter.current')
    if (current?.textContent !== '学习交流') return false
    const tab = current.getBoundingClientRect()
    const bar = document.querySelector('.filters').getBoundingClientRect()
    return tab.left >= bar.left && tab.right <= bar.right
  })()`, '切回校园后已选的末尾分类应在可见区域内')
  await clickElement(`document.querySelector('.search')`)
  await wait(searching, '首页搜索入口直接聚焦输入框')
  await screenshot('discover')
  const search = async keyword => {
    await fill('.search-input input', keyword)
    await clickElement(`document.querySelector('.search-action')`)
  }
  const resetSearch = () => clickElement(`document.querySelector('.reset-search')`)
  await fill('.search-input input', '图书')
  await search(' 图书馆 ')
  await wait(`document.querySelector('.result .campus-card .highlight')?.textContent === '图书馆'`, '连续输入后按钮搜索最新关键词，结果使用校园卡片')
  assert.ok(await evaluate(`document.querySelector('.campus-nav .current')?.textContent.trim() === '发现' &&
    !document.querySelector('.history, .hot-list') && document.querySelector('.search-input input').value === '图书馆'`),
    '搜索后保留关键词和新版底栏，收起历史与热榜')
  await screenshot('discover-results')
  await clickElement(`document.querySelector('.result .highlight')`)
  await wait(`document.querySelector('.detail-nav .back')`, '点高亮正文进入帖子')
  await clickElement(`document.querySelector('.detail-nav .back')`)
  await wait(`document.querySelector('.result .highlight') && !document.querySelector('.detail')`, '返回保留结果')
  assert.equal(await evaluate(searching), false, '返回结果时不再次自动聚焦')
  feedItems = []
  await search('通宵自习室')
  await wait(`document.querySelector('.discover-empty')`, '无匹配提示')
  await screenshot('discover-empty')
  await click('修改关键词')
  await wait(`${searching} && document.activeElement.value === '通宵自习室'`, '修改关键词保留原词并重新聚焦')
  await resetSearch()
  await wait(`document.querySelectorAll('.word').length === 2 && document.querySelector('.rank-row')`, '清除关键词恢复历史和榜单')
  feedItems = [post]
  await click('图书馆')
  await wait(`document.querySelector('.result .highlight')`, '点击历史词重新查询')
  await resetSearch()
  await wait(`document.querySelectorAll('.word').length === 2 && document.querySelector('.word').textContent.trim() === '图书馆'`, '历史去重并按最近使用排序')
  await click('管理')
  await clickElement(`document.querySelector('[aria-label="删除搜索记录 图书馆"]')`)
  await wait(`document.querySelectorAll('.word').length === 1 && !document.querySelector('.result')`, '删除单条记录不触发搜索')
  await click('完成')
  await click('管理')
  await click('清空')
  await wait(`!document.querySelector('.history') && !uni.getStorageSync('campus-wall-search')`, '清空历史后收起整块并清理本地记录')
  feedItems = [{ ...post, content: 'C++ 和 c++ <b>原文</b>' }]
  nextItems = [{ ...post, id: 'second', content: '复习资料📚\n'.repeat(55) + '继续学 C++' }]
  await evaluate(`(() => {
    const input = document.querySelector('.search-input input')
    input.focus()
    for (const word of ['旧词', 'c++']) {
      input.value = word
      input.dispatchEvent(new Event('input', { bubbles: true }))
    }
    input.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', bubbles: true }))
  })()`)
  await wait(`document.querySelector('.result .wide')`, '快速改词后按回车提交')
  assert.deepEqual(await evaluate(`Array.from(document.querySelectorAll('.highlight'), el => el.textContent)`), ['C++', 'c++'],
    '按最新词逐处高亮，特殊符号按字面匹配，保留大小写')
  assert.equal(await evaluate(`document.querySelector('.post-preview').textContent`), feedItems[0].content, '正文保留原始文本')
  failFeed = true
  await clickElement(`document.querySelector('.result .wide')`)
  await wait(`document.querySelector('.result .state .link') && document.querySelectorAll('.result .post-card').length === 1`, '翻页失败保留已有结果')
  failFeed = false
  await clickElement(`document.querySelector('.result .state .link')`)
  await wait(`document.querySelector('.result .feed-end') && document.querySelectorAll('.result .highlight').length === 3`, '重试追加高亮结果并显示末页')
  assert.ok(await evaluate(`(() => {
    const preview = document.querySelectorAll('.result .post-preview')[1]
    return preview.querySelector('.highlight').getBoundingClientRect().bottom <= preview.getBoundingClientRect().bottom &&
      preview.textContent.startsWith('…') && preview.textContent.isWellFormed()
  })()`), '长帖末尾的命中词在预览内可见，截取时保留完整字符')
  nextItems = []
  await clickElement(`document.querySelector('[aria-label="消息"]')`)
  await wait(`document.querySelector('.inbox') !== null`, '消息导航')
  await wait(`document.querySelector('.uni-modal')?.textContent.includes('选择联调身份')`, '未登录访问消息时提示登录')
  await clickElement(`Array.from(document.querySelectorAll('.uni-modal__btn')).find(button => button.textContent.trim() === '取消')`)
  await wait(`!document.querySelector('.uni-modal')?.offsetHeight`, '关闭登录提示后可继续导航')
  await screenshot('messages')
  await clickElement(`document.querySelector('[aria-label="我的"]')`)
  await wait(`document.querySelector('.mine') !== null`, '个人中心导航')
  await screenshot('mine')
  await clickElement(`document.querySelector('.edit')`)
  await wait(`document.querySelector('.login-sheet') !== null`, '登录面板')
  await screenshot('login')
  await clickElement(`document.querySelector('.sheet-close[aria-label="关闭"]')`)
  await wait(`!document.querySelector('.login-sheet')`, '关闭测试身份面板')
  feedItems = []
  await send('Page.navigate', { url: origin + '/?theme=empty#/pages/campus/index' })
  await wait(`document.querySelector('.feed-empty') !== null`, '空列表反馈')
  await screenshot('empty')
  failFeed = true
  await send('Page.reload')
  await wait(`document.querySelector('.state .link') !== null`, '请求失败反馈')
  await screenshot('error')
  failFeed = false
  feedItems = [post]
  await clickElement(`document.querySelector('.state .link')`)
  await wait(`document.querySelector('.post-card') !== null`, '重试恢复帖子列表')
  hotItems = []
  const photo = '/static/wall/campus/scenery.svg'
  feedItems = [{ ...post, author: '很长的校园昵称'.repeat(4), content: post.content.repeat(8), images: [photo],
    views: 1234567, createdAt: new Date(Date.now() - 2 * 86400000).toISOString() }]
  nextItems = [2, 3, 4].map(count => ({ ...post, pinned: false, id: 'grid-' + count, images: Array(count).fill(photo) }))
  await send('Emulation.setDeviceMetricsOverride', { width: 320, height: 844, deviceScaleFactor: 1, mobile: true })
  await send('Page.navigate', { url: origin + '/?theme=gallery#/pages/campus/index' })
  await wait(`document.querySelector('.grid.single') && !document.querySelector('.photo-state')`, '单图加载')
  assert.ok(await evaluate(`(() => {
    const rect = s => document.querySelector(s).getBoundingClientRect()
    const name = document.querySelector('.post-author'), copy = document.querySelector('.post-preview')
    return !document.querySelector('.hot-strip') && rect('.filters').top === rect('.campus-header').bottom &&
      name.scrollWidth > name.clientWidth && rect('.verified-mark').right <= rect('.post-pin').left &&
      rect('.post-pin').right < rect('.post-card').right && Math.abs(rect('.campus-photo').width / rect('.campus-photo').height - 16/9) < .01 &&
      Math.abs(copy.clientHeight - 4 * parseFloat(getComputedStyle(copy).lineHeight)) < 1 && document.querySelector('.expand') &&
      getComputedStyle(document.querySelector('.campus-scenery')).opacity === '0.15'
  })()`), '窄屏收起空热榜，截断长昵称和长文，保留认证与置顶，淡化单图帖底景')
  assert.ok(await evaluate(`(() => {
    const meta = document.querySelector('.post-meta')
    const [date, views] = meta.querySelectorAll('uni-text')
    const bottom = meta.getBoundingClientRect().bottom
    return date.textContent.includes(':') && views.textContent === '1234567' &&
      [date, views].every(item => item.getBoundingClientRect().bottom <= bottom && item.scrollWidth <= item.clientWidth) &&
      views.getBoundingClientRect().right < document.querySelector('.plane').getBoundingClientRect().left
  })()`), '日期和七位浏览量保持一行，避开纸飞机')
  await clickElement(`document.querySelector('.feed .wide')`)
  await wait(`document.querySelector('.loading-more') && document.querySelectorAll('.post-card').length === 1`, '翻页时保留首屏')
  await wait(`document.querySelector('.feed-end') && document.querySelectorAll('.post-card').length === 4`, '追加至末页')
  assert.ok(await evaluate(`[...document.querySelectorAll('.grid:not(.single)')].every(grid => {
    const cell = grid.querySelector('.campus-photo')
    const cols = grid.children.length === 3 ? 3 : 2
    return Math.abs(cell.offsetHeight - cell.offsetWidth) <= 1 && Math.abs(cell.offsetWidth * cols + (cols-1) * 5 - grid.offsetWidth) <= 2
  })`), '双图和四图两列，三图三列，缩略图正方形')
  const regular = '.campus-card:not(.pinned)'
  // 翻页后的首张卡片会出现在「加载更多」原处，先移开鼠标，等飞机复位再量起点。
  await send('Input.dispatchMouseEvent', { type: 'mouseMoved', x: 1, y: 1 })
  await wait(`getComputedStyle(document.querySelector('${regular} .glider')).transform === 'none'`, '翻页后纸飞机回到起点')
  const point = await evaluate(`(() => {
    const card = document.querySelector('${regular}')
    card.scrollIntoView({block:'center'})
    return {x:120, y:card.getBoundingClientRect().top + 55}
  })()`)
  const launch = await evaluate(planeX(regular))
  await send('Input.dispatchMouseEvent', { type: 'mouseMoved', ...point })
  await wait(`Math.abs(${planeX(regular)} - ${launch + 61}) < 1 &&
    getComputedStyle(document.querySelector('${regular} .campus-photo uni-image')).transform.includes('1.035')`,
    '320px 窄屏普通帖飞行 61px，配图在原位放大')
  await send('Input.dispatchMouseEvent', { type: 'mouseMoved', x: 1, y: 1 })
  await clickElement(`document.querySelector('.expand')`)
  await wait(`document.querySelector('.post-section') !== null`, '展开全文进入详情')
  await wait(`document.querySelector('.detail-nav.sky') && document.querySelector('.post-section .post-pin') &&
    document.querySelector('.post-section .verified-mark') && document.querySelector('.comment-empty') &&
    !document.querySelector('.poster')`, '纯文字帖保留置顶、认证与评论空态，不留封面占位')
  await clickElement(`document.querySelector('.detail-nav .back')`)
  await wait(`document.querySelector('.campus-card') && !document.querySelector('.detail')`, '详情返回列表')
  nextItems = []
  feedItems = [{ ...post, images: ['/api/v1/test-photo'] }]
  await send('Page.navigate', { url: origin + '/?theme=photo-error#/pages/campus/index' })
  await wait(`document.querySelector('.photo-state')?.textContent.includes('图片加载中')`, '图片原位加载提示')
  const photoHeight = await evaluate(`document.querySelector('.campus-photo').offsetHeight`)
  await send('Fetch.fulfillRequest', { requestId: heldImage, responseCode: 404 })
  await wait(`document.querySelector('.photo-state')?.textContent === '图片加载失败'`, '图片原位失败反馈')
  assert.equal(await evaluate(`document.querySelector('.campus-photo').offsetHeight`), photoHeight, '失败不改变图片尺寸')
  hotItems = [post]
  feedItems = [post]
  await send('Emulation.setDeviceMetricsOverride', { width: 520, height: 844, deviceScaleFactor: 1, mobile: true })
  await evaluate(`localStorage.setItem('campus-wall-session', 'browser-fixture')`)
  for (const [route, selector] of [
    ['post/index?id=theme-post', '.post-section'],
    ['publish/index?category=life', '.post-draft'],
    ['verification/index', '.wizard'],
    ['report/index?id=theme-post', '.report-card'],
    ['inbox/index?type=comment', '.wall-page'],
  ]) {
    await send('Page.navigate', { url: origin + '/?theme=' + encodeURIComponent(route) + '#/pages/' + route })
    await wait(`document.querySelector(${JSON.stringify(selector)}) !== null`, route + ' 页面渲染')
    await screenshot(route.split('/')[0])
  }
  const comment = { author: '南风过境', content: '明天也要抬头看一眼。', createdAt: post.createdAt,
    avatar: '', images: [], replies: [], likes: 2, liked: false }
  comments = Array.from({ length: 9 }, (_, i) => ({ ...comment, id: 'root-' + i }))
  comments[0].replies = [{ ...comment, id: 'reply', postAuthor: true, author: post.author, content: '明天见！'.repeat(100) }]
  detailPost = { ...post, pinned: false, images: [photo, '/static/wall/campus/sky.svg'], comments: 10 }
  await send('Emulation.setDeviceMetricsOverride', { width: 320, height: 640, deviceScaleFactor: 1, mobile: true })
  await send('Page.navigate', { url: origin + '/?theme=poster#/pages/post/index?id=theme-post&commentId=reply' })
  await wait(`(() => {
    const nav = document.querySelector('.detail-nav.solid'), reply = document.querySelector('#comment-reply')
    if (!nav || !reply) return false
    const gap = reply.getBoundingClientRect().top - nav.getBoundingClientRect().bottom
    return gap >= 0 && gap < 12
  })()`, '通知定位在固定导航下方')
  await clickElement(`document.querySelector('#comment-reply .reply')`)
  await wait(`document.querySelector('.as-sheet .send-comment[disabled]')`, '空回复禁止发表')
  assert.ok(await evaluate(`document.querySelector('.quote').offsetHeight < 24 &&
    document.querySelector('.comment-dialog').scrollHeight <= document.querySelector('.comment-dialog').clientHeight`),
    '长引用只占一行，窄屏仍可直接添加图片')
  await fill('.comment-dialog textarea', '约好了')
  await wait(`document.querySelector('.length').textContent === '3 / 500' && !document.querySelector('.send-comment[disabled]')`, '实时字数和发表状态')
  await click('取消')
  await wait(`!document.querySelector('.as-sheet')`, '取消回复')
  await evaluate('window.scrollTo(0, 0)')
  await wait(`!document.querySelector('.detail-nav.solid') && !document.querySelector('.poster .photo-state')`, '回到封面恢复透明导航')
  assert.ok(await evaluate(`document.querySelector('.poster').offsetWidth === innerWidth &&
    document.querySelector('.photo-count').textContent === '1 / 2' &&
    document.querySelector('.composer').getBoundingClientRect().bottom === innerHeight`), '多图满宽、计数及底栏固定')
  await clickElement(`document.querySelector('.favorite')`)
  await wait(`document.querySelector('.favorite.saved')`, '收藏成功反馈')
  await click('时间')
  await wait(`document.querySelector('.comment-row')?.id === 'comment-root-8'`, '时间排序更新评论')
  assert.equal(runtimeErrors, 0, '运行时错误')
  console.log('校园、发现与搜索、帖子详情浏览器验证通过，覆盖四种屏宽、分类、悬停和触控、搜索历史与高亮、长文多图、翻页、空态、失败重试、通知定位、回复与收藏，运行时错误 0')
  await send('Browser.close', {}, null)
} finally {
  socket?.close()
  chrome.kill()
}
