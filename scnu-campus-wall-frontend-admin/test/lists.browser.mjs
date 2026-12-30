import { spawn } from 'node:child_process'
import { mkdir, writeFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import assert from 'node:assert/strict'

// 使用本机 Chrome DevTools 协议，无额外浏览器测试依赖；仅连接测试服务。
const log = resolve('../log/admin-browser')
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
    if (message.method === 'Runtime.bindingCalled' && message.params.name === '__reportBrowserError') { runtimeErrors++; console.error('BROWSER_EVENT ' + message.params.payload) }
    if (message.method === 'Page.javascriptDialogOpening') void send('Page.handleJavaScriptDialog', { accept: true })
  })
  const target = await send('Target.createTarget', { url: 'about:blank' })
  sessionId = (await send('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await send('Page.enable')
  await send('Runtime.enable')
  await send('Runtime.addBinding', { name: '__reportBrowserError' })
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `
    window.addEventListener('error', event => { if (typeof event.message === 'string') window.__reportBrowserError(JSON.stringify({kind:event.message.includes('ResizeObserver')?'resize-observer':'window-error',view:location.hash,width:innerWidth})) });
    window.addEventListener('unhandledrejection', () => window.__reportBrowserError('promise-rejection'));
  ` })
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
    const clicked = await evaluate(`(() => { const element = ${expression}; if (!element) return false; element.click(); return true; })()`)
    assert.ok(clicked, '操作按钮应存在')
  }
  const click = text => clickElement(`Array.from(document.querySelectorAll('button')).find(button => button.textContent.trim() === ${JSON.stringify(text)})`)
  const fill = (selector, value) => evaluate(`(() => { const input = document.querySelector(${JSON.stringify(selector)}); input.value = ${JSON.stringify(value)}; input.dispatchEvent(new Event('input', {bubbles:true})); input.dispatchEvent(new Event('change', {bubbles:true})); })()`)
  const reloadPage = async () => {
    await wait(`typeof window.__testDocumentId==='string'`,'测试文档已初始化');
    const previous=await evaluate('window.__testDocumentId');
    await send('Page.reload');
    await wait(`typeof window.__testDocumentId==='string' && window.__testDocumentId!==${JSON.stringify(previous)}`,'刷新已进入新文档');
  }
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `
    window.__testDocumentId=crypto.randomUUID();
    window.__requests=[];
    window.fetch=async (url, options={})=>{
      const parsed=new URL(String(url),location.origin);
      let body={};
      if(parsed.pathname.endsWith('/csrf')) body={headerName:'X-CSRF',token:'test-only'};
      else if(parsed.pathname.endsWith('/me')) body={username:'list-test'};
      else if(parsed.pathname.endsWith('/audits/settings')) body={aliyunEnabled:false,bailianEnabled:false,aliyunConfigured:false,bailianConfigured:false};
      else if(parsed.pathname.endsWith('/categories')) body=[{id:'long-category',code:'c'.repeat(24),label:'长分类'.repeat(8),sortOrder:65535,publishable:true}];
      else if(parsed.pathname.includes('/pages')) {
        window.__requests.push(parsed.pathname+parsed.search);
        if(sessionStorage.getItem('list-expire')) {sessionStorage.removeItem('list-expire');return new Response('{"message":"登录已失效"}',{status:401});}
        if(sessionStorage.getItem('list-delay')) {sessionStorage.removeItem('list-delay');window.__slowStarted=true;await new Promise(resolve=>setTimeout(resolve,600));window.__slowCompleted=true;}
        if(sessionStorage.getItem('list-fail')) {sessionStorage.removeItem('list-fail');return new Response('upstream unavailable',{status:500});}
        const count=Number(sessionStorage.getItem('list-count')||'21');
        const page=Number(parsed.searchParams.get('page')||1);
        const key=parsed.pathname.split('/')[4];
        const status=parsed.searchParams.get('status')||'pending';
        const rows=Array.from({length:count},(_,i)=>({id:key+'-'+i,postId:'post-'+i,authorId:'a'.repeat(64),userCode:'user-'+i+'a'.repeat(48),nickname:'昵称'.repeat(12),banned:false,scene:'POST',text:'审核'+i,content:i===0?'a'.repeat(46):'内容'+i,images:[],status,type:'其他',reason:'原因'+i,reporterId:'r'.repeat(64),userId:'u'.repeat(64),processedBy:null,processingRemark:null,processedAt:null,createdAt:'2026-12-05T00:00:00Z',updatedAt:'2026-12-05T00:00:00Z'}));
        body={items:rows.slice((page-1)*20,page*20),total:count};
      } else body=[];
      return new Response(JSON.stringify(body),{status:200,headers:{'Content-Type':'application/json'}});
    };
  ` });
  const origin=process.env.TEST_ORIGIN||'http://127.0.0.1:5174';
  const emptyTitles={audits:'暂无待人工审核的内容',reports:'暂无待处理举报',posts:'暂无帖子',comments:'暂无评论',users:'暂无用户',feedback:'暂无待处理反馈'};
  for(const [key,title] of [['audits','内容审核'],['reports','举报处理'],['posts','帖子管理'],['comments','评论管理'],['users','用户管理'],['feedback','反馈管理']]) {
    await send('Page.navigate',{url:origin+'/#'+key});
    await reloadPage();
    await wait(`document.querySelector('h1')?.textContent===${JSON.stringify(title)} && document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false'`,title+'初始加载');
    for(const count of [0,1,19,20,21,40,41]) {
      await evaluate(`sessionStorage.setItem('list-count',${JSON.stringify(String(count))})`);
      await reloadPage();
      await wait(`document.querySelector('h1')?.textContent===${JSON.stringify(title)} && document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && document.querySelectorAll('tbody tr.el-table__row').length===${Math.min(count,20)}`,title+'首屏'+count);
      assert.equal(await evaluate(`document.querySelector('.el-pagination__total').textContent.includes('${count}')`),true,title+'总数');
      if(count===0) {
        assert.equal(await evaluate(`document.querySelector('.list-footer .empty-state h3')?.innerText`),emptyTitles[key],title+'空态与当前列表一致');
        assert.equal(await evaluate(`document.querySelectorAll('.el-table__body-wrapper:has(.el-table__empty-block)').length===0 || !document.querySelector('.el-table__body-wrapper').offsetHeight`),true,title+'空态无重复占位行');
      }
      const last=Math.max(1,Math.ceil(count/20));
      if(last>1) {
        await clickElement(`Array.from(document.querySelectorAll('.el-pager li.number')).find(item=>item.textContent.trim()==='${last}')`);
        await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && document.querySelectorAll('tbody tr.el-table__row').length===${count-(last-1)*20} && document.querySelector('.el-pager li.is-active')?.textContent.trim()==='${last}'`,title+'末页'+count);
        await clickElement(`document.querySelector('.btn-prev')`);
        await wait(`document.querySelector('.el-pager li.is-active')?.textContent.trim()==='${last-1}' && document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false'`,title+'上一页');
      }
    }
    for(const value of ['', '0', '-1', '1.5', 'invalid', '999999999999999999']) {
      await fill('.el-pagination__editor input',value);
      await evaluate(`document.querySelector('.el-pagination__editor input').blur()`);
      await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false'`,title+'跳页边界');
      assert.equal(await evaluate(`Number(document.querySelector('.el-pager li.is-active').textContent)>=1 && Number(document.querySelector('.el-pager li.is-active').textContent)<=3`),true,title+'非法跳页不越界');
    }
    const requestsBeforeScroll=await evaluate('window.__requests.length');
    for(const width of [600,390,1280]) {
      await send('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:false});
      await evaluate(`new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))`);
      assert.equal(await evaluate(`document.documentElement.scrollWidth<=document.documentElement.clientWidth`),true,title+'长标识窄屏不撑开页面');
    }
    await evaluate(`(() => {
      const area=document.querySelector('.queue')||document.querySelector('.page-content');
      area.scrollTop=area.scrollHeight;
      return new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)));
    })()`);
    assert.equal(await evaluate('window.__requests.length'),requestsBeforeScroll,title+'滚动不追加请求');
    await evaluate(`sessionStorage.setItem('list-fail','true')`);
    await reloadPage();
    await wait(`document.querySelector('.list-footer [role="alert"]')?.textContent.includes('请求失败')`,title+'非JSON失败反馈');
    await click('重试加载');
    await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && !document.querySelector('.list-footer [role="alert"]') && document.querySelectorAll('tbody tr.el-table__row').length===20`,title+'重试恢复');
    await evaluate(`sessionStorage.setItem('list-delay','true')`);
    await reloadPage();
    await wait(`window.__slowStarted===true`,title+'延迟加载开始');
    const destination=key==='posts'?'评论管理':'帖子管理';
    await click(destination);
    await wait(`window.__slowCompleted===true && document.querySelector('h1')?.textContent===${JSON.stringify(destination)} && document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false'`,title+'离页后迟到响应不覆盖新页面');
    assert.equal(await evaluate(`document.querySelector('.list-footer [role="alert"]')===null`),true);
    await evaluate(`sessionStorage.setItem('list-expire','true')`);
    await send('Page.navigate',{url:origin+'/#'+key});
    await wait(`document.querySelector('h1')?.textContent==='管理端登录'`,title+'401返回登录');
  }
  await send('Page.navigate',{url:origin+'/#posts'});
  await reloadPage();
  await wait(`document.querySelector('h1')?.textContent==='帖子管理' && document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false'`,'合法hash直达');
  await click('用户管理');
  await wait(`document.querySelector('h1')?.textContent==='用户管理'`,'菜单导航');
  await evaluate('history.back()');
  await wait(`document.querySelector('h1')?.textContent==='帖子管理'`,'浏览器后退');
  await evaluate('history.forward()');
  await wait(`document.querySelector('h1')?.textContent==='用户管理'`,'浏览器前进');
  await evaluate(`location.hash='invalid-view'`);
  await wait(`document.querySelector('nav')!==null && document.querySelector('h1')!==null`,'非法hash保持可用页面');
  await evaluate(`location.hash=''`);
  await wait(`document.querySelector('nav')!==null && document.querySelector('h1')!==null`,'空hash保持可用页面');
  await click('分类管理');
  await wait(`document.querySelector('h1')?.textContent==='分类管理' && document.querySelectorAll('tbody tr.el-table__row').length===1`,'长分类字段显示');
  assert.equal(await evaluate(`document.querySelector('.category-preview')?.textContent.includes('长分类'.repeat(8))`),true,'微信发布预览显示可发布的分类全名');
  await click('仅浏览 0');
  await wait(`!document.querySelector('tbody tr.el-table__row') && document.querySelector('.category-preview').textContent.includes('长分类')`,'管理列表筛选不改变微信预览');
  await click('全部 1');
  for(const width of [600,390,1280]) {
    await send('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:false});
    await evaluate(`new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))`);
    assert.equal(await evaluate(`document.documentElement.scrollWidth<=document.documentElement.clientWidth`),true,'长分类字段不撑开页面');
  }
  // 压缩可用高度，让末尾菜单与页签都排到背景上，命中检测使用实际屏幕坐标。
  await send('Emulation.setDeviceMetricsOverride',{width:1280,height:500,deviceScaleFactor:1,mobile:false});
  for (const title of ['内容审核','举报处理','评论管理','反馈管理','校园墙助手','帖子管理']) {
    await clickElement(`Array.from(document.querySelectorAll('nav button')).find(b=>b.textContent.trim()===${JSON.stringify(title)})`);
    await wait(`document.querySelector('h1')?.textContent===${JSON.stringify(title)}`,title+'菜单切换');
  }
  const hit = async selector => {
    const point = await evaluate(`(() => {
      const b = document.querySelector(${JSON.stringify(selector)});
      if (!b) return null;
      b.scrollIntoView({block:'nearest'});
      const {x,y,width,height} = b.getBoundingClientRect();
      const point = {x:x+width/2,y:y+height/2};
      return b.contains(document.elementFromPoint(point.x,point.y)) ? point : null;
    })()`);
    assert.ok(point,selector+'可见且未被背景遮挡');
    for (const type of ['mousePressed','mouseReleased']) await send('Input.dispatchMouseEvent',{type,...point,button:'left',clickCount:1});
  };
  await hit('nav [aria-label="反馈管理"]');
  await wait(`document.querySelector('h1')?.textContent==='反馈管理'`,'图上菜单点击可用');
  const positions = () => evaluate(`[...document.querySelectorAll('nav button,.page-tab button,.more-tabs,.admin-tools,.page-heading,.panel')].map(el=>{
    const {x,y,width,height}=el.getBoundingClientRect();
    return [x,y,width,height];
  })`);
  const withArt = await positions();
  for (const selector of ['.page-tabs','.sidebar']) {
    assert.equal(await evaluate(`(() => {
      const region=document.querySelector('${selector}'), bg=getComputedStyle(region,'::before');
      return bg.backgroundImage!=='none' && +bg.opacity>0 && +bg.opacity<=0.3 &&
        bg.pointerEvents==='none' && getComputedStyle(region).opacity==='1';
    })()`),true,selector+'仅装饰背景降低不透明度且不接收点击');
  }
  await evaluate(`const noArt = document.createElement('style'); noArt.textContent='.page-tabs::before,.sidebar::before { content: none !important }'; document.head.append(noArt); void 0`);
  assert.deepEqual(await positions(),withArt,'校景不占空间，隐藏背景不移动功能区');
  await evaluate('noArt.remove()');
  await hit('.page-tab:nth-last-child(2) .tab-select');
  await wait(`document.querySelector('.page-tab:nth-last-child(2)').classList.contains('active')`,'校景上方的页签可直接点击');
  const tools = await evaluate(`document.querySelector('.admin-tools').getBoundingClientRect().x`);
  await hit('.page-tabs .more-tabs');
  const nextTab = await evaluate(`document.querySelector('.tab-menu button').textContent.trim()`);
  await hit('.tab-menu button');
  await wait(`document.querySelector('.page-tab [aria-current="page"]')?.textContent.trim()===${JSON.stringify(nextTab)} && document.querySelector('h1').textContent===${JSON.stringify(nextTab)}`,'溢出页签可切换且当前页可见');
  await hit('.page-tab.active .close-tab');
  await wait(`document.querySelector('h1').textContent!==${JSON.stringify(nextTab)}`,'关闭当前页签切换到相邻页面');
  await hit('[aria-label="收起导航"]');
  await hit('[aria-label="展开导航"]');
  assert.equal(await evaluate(`document.querySelector('.admin-tools').getBoundingClientRect().x`),tools,'页签增减、导航折叠不挤占账号区');
  await send('Emulation.setDeviceMetricsOverride',{width:360,height:540,deviceScaleFactor:1,mobile:false});
  await hit('.mobile-nav-toggle');
  await evaluate(`new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))`);
  assert.equal(await evaluate(`document.activeElement===document.querySelector('nav [aria-current="page"]')`),true,'窗口缩窄后立即打开菜单，焦点留在当前入口');
  await hit('nav [aria-label="校园墙助手"]');
  await wait(`document.querySelector('h1').textContent==='校园墙助手' && !document.querySelector('nav').offsetWidth`,'移动端菜单可滚到背景区域并正常切换');
  await hit('.mobile-nav-toggle');
  await send('Emulation.setDeviceMetricsOverride',{width:1280,height:720,deviceScaleFactor:1,mobile:false});
  await wait(`document.querySelector('.mobile-nav-toggle').getAttribute('aria-expanded')==='false'`,'切回桌面收起移动菜单');
  await send('Emulation.setDeviceMetricsOverride',{width:360,height:540,deviceScaleFactor:1,mobile:false});
  assert.equal(await evaluate(`document.querySelector('.mobile-backdrop')===null`),true,'再次缩窄不会残留遮罩');
  assert.equal(runtimeErrors,0,'浏览器运行时错误');
  console.log('PASS：六类列表分页、空态与错误恢复，路由导航，分类预览，校景区域的菜单与页签点击、折叠和移动切换，运行时错误0（模拟接口）');
  await send('Browser.close',{},null);
} finally {socket?.close();chrome.kill()}
