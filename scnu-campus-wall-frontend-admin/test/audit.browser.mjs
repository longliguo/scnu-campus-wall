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
    if (message.method === 'Runtime.bindingCalled' && message.params.name === '__reportBrowserError') runtimeErrors++
    if (message.method === 'Page.javascriptDialogOpening') void send('Page.handleJavaScriptDialog', { accept: true })
  })
  const target = await send('Target.createTarget', { url: 'about:blank' })
  sessionId = (await send('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await send('Page.enable')
  await send('Runtime.enable')
  await send('Runtime.addBinding', { name: '__reportBrowserError' })
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `
    window.addEventListener('error', event => { if (typeof event.message === 'string') window.__reportBrowserError('window-error') });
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
    const previous=await evaluate('window.__testDocumentId');
    await send('Page.reload');
    await wait(`typeof window.__testDocumentId==='string' && window.__testDocumentId!==${JSON.stringify(previous)}`,'刷新已进入新文档');
  }
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `
    window.__testDocumentId=crypto.randomUUID();
    window.__decisions = [];
    window.__logins = [];
    window.__settings = JSON.parse(sessionStorage.getItem('audit-settings-fixture') || '{"aliyunEnabled":true,"bailianEnabled":false,"aliyunConfigured":true,"bailianConfigured":false}');
    window.__settingsSaves = [];
    const image='data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/X7sAAAAASUVORK5CYII=';
    const rows = Array.from({length:21},(_,i)=>({id:'audit-'+i,scene:'POST',authorId:'test-user',text:i===0?'<img src=x onerror="window.__xss=true">'+String.fromCharCode(10)+'长正文'.repeat(1300):'审核样本'+i,images:i===0?[image+'#one',image+'#two','data:image/png;base64,broken']:[],status:'PENDING',reason:'审核说明'+String.fromCharCode(10)+'<script>window.__xss=true</script>',createdAt:'2026-12-02T00:00:00Z'}));
    window.fetch = async (url,options={}) => {
      let body;
      if(String(url).includes('/csrf')) body={headerName:'X-CSRF',token:'test-only'};
      else if(String(url).endsWith('/login')) {window.__logins.push(Object.fromEntries(new URLSearchParams(options.body)));if(window.__loginWait){window.__loginWait=false;await new Promise(resolve=>window.__finishLogin=resolve);}if(window.__loginFail){window.__loginFail=false;throw new TypeError('network');}window.__expired=false;return new Response(null,{status:204});}
      else if(String(url).endsWith('/logout')) {if(window.__logoutFail){window.__logoutFail=false;return new Response('unavailable',{status:500});}window.__expired=true;return new Response(null,{status:204});}
      else if(String(url).includes('/me')) {if(window.__expired)return new Response('{}',{status:401});body={username:'test-operator'};}
      else if(String(url).endsWith('/audits/settings')) {if(options.method==='PUT'){if(window.__settingsFail){window.__settingsFail=false;return new Response(JSON.stringify({message:'测试保存失败'}),{status:500,headers:{'Content-Type':'application/json'}});}const value=JSON.parse(options.body);window.__settingsSaves.push(value);Object.assign(window.__settings,value);sessionStorage.setItem('audit-settings-fixture',JSON.stringify(window.__settings));}body=window.__settings;}
      else if(String(url).includes('/audits/pages')) {if(window.__refreshFail){window.__refreshFail=false;return new Response('unavailable',{status:500});}const page=Number(new URL(String(url),location.origin).searchParams.get('page'));const status=new URL(String(url),location.origin).searchParams.get('status')||'PENDING';body={items:rows.slice((page-1)*20,page*20).map(row=>({...row,status})),total:rows.length};}
      else if(String(url).includes('/decision')) {window.__decisionId=String(url).split('/').at(-2);window.__decisions.push(JSON.parse(options.body));if(window.__decisionDelay){window.__decisionDelay=false;await new Promise(resolve=>window.__finishDecision=resolve);}if(window.__decisionFailure){const code=window.__decisionFailure;window.__decisionFailure=0;return new Response(JSON.stringify({message:'测试审核失败'}),{status:code,headers:{'Content-Type':'application/json'}});}body={};}
      else body={items:[],total:0};
      return new Response(JSON.stringify(body),{status:200,headers:{'Content-Type':'application/json'}});
    };
  ` })
  await send('Page.navigate', {url:(process.env.TEST_ORIGIN || 'http://127.0.0.1:5174')+'/#audits'})
  await wait(`document.querySelector('h1')?.textContent === '内容审核' && document.querySelectorAll('tbody tr.el-table__row').length === 20`, '显示待审核首屏')
  assert.ok(await evaluate(`document.querySelector('.audit-detail .full-content')?.textContent.length > 3900`), '桌面首条审核全文直接可读')
  await clickElement(`document.querySelectorAll('.queue-entry')[1]`)
  await wait(`document.querySelector('.audit-detail .full-content')?.textContent === '审核样本1'`, '选择队列第二条同步更新详情')
  await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 800, deviceScaleFactor: 1, mobile: false })
  assert.equal(await evaluate(`(() => {const paper=document.querySelector('.letter');return paper.scrollHeight===paper.clientHeight})()`),true,'信纸装饰不让短正文和审核说明多出滚动条')
  await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false })
  await clickElement(`document.querySelector('[aria-label="下一条"]')`)
  await wait(`document.querySelector('.audit-detail .full-content')?.textContent==='审核样本2'`, '下一条切换审核对象')
  await clickElement(`document.querySelector('[aria-label="上一条"]')`)
  await click('拒绝')
  await wait(`document.querySelector('.decision [role="alert"]')?.textContent==='请填写拒绝原因'`, '双栏拒绝必填原因')
  assert.equal(await evaluate('window.__decisions.length'),0)
  await fill('#inline-audit-reason', '  重复内容  ')
  await evaluate('window.__decisionFailure=500;window.__decisionDelay=true')
  await click('拒绝')
  await wait(`typeof window.__finishDecision==='function' && document.querySelector('#inline-audit-reason').disabled`, '提交期间禁用双栏审核')
  assert.ok(await evaluate(`[...document.querySelectorAll('.queue-entry,.record-controls button,.status-filter button,.el-pager li')].every(b=>b.disabled||b.classList.contains('is-disabled'))`),'提交中不能切换审核对象')
  await evaluate('window.__finishDecision()')
  await wait(`document.querySelector('.decision [role="alert"]')?.textContent==='测试审核失败'`, '双栏保留失败反馈')
  assert.equal(await evaluate(`document.querySelector('#inline-audit-reason').value.trim()`),'重复内容')
  await click('拒绝')
  await wait(`window.__decisions.length===2 && document.querySelector('.queue-entry').getAttribute('aria-pressed')==='true'`, '拒绝成功刷新队列')
  assert.equal(await evaluate('window.__decisionId'),'audit-1')
  assert.deepEqual(await evaluate('window.__decisions[1]'),{approved:false,reason:'重复内容'})
  await click('通过审核')
  await wait(`window.__decisions.length===3 && !document.querySelector('#inline-audit-reason')?.disabled`, '双栏通过审核')
  assert.equal(await evaluate('window.__decisionId'),'audit-0')
  assert.deepEqual(await evaluate('window.__decisions[2]'),{approved:true,reason:''})
  await click('自动审核配置')
  await wait(`document.querySelector('#aliyun-audit-enabled') && !document.querySelector('fieldset').disabled`, '审核配置加载')
  await clickElement(`document.querySelector('#aliyun-audit-enabled')`)
  await click('保存审核配置')
  await wait(`window.__settingsSaves.length === 1 && document.body.textContent.includes('审核配置已保存')`, '审核配置保存反馈')
  assert.deepEqual(await evaluate('window.__settingsSaves[0]'), { aliyunEnabled: false, bailianEnabled: false })
  await evaluate('window.__settingsFail = true')
  await clickElement(`document.querySelector('#bailian-audit-enabled')`)
  await click('保存审核配置')
  await wait(`document.body.textContent.includes('测试保存失败')`, '保存失败明确反馈')
  assert.equal(await evaluate(`document.querySelector('#bailian-audit-enabled').checked`), true)
  await reloadPage()
  await wait(`document.querySelector('.audit-detail .full-content') !== null`, '刷新后恢复双栏审核')
  await click('自动审核配置')
  await wait(`window.__settingsSaves?.length === 0 && document.querySelector('#aliyun-audit-enabled')?.checked === false && document.querySelector('fieldset')?.disabled === false`, '重新加载后保留已保存的开关')
  assert.equal(await evaluate(`document.querySelector('#bailian-audit-enabled').checked`), false)
  await clickElement(`document.querySelector('.settings-card').closest('.el-drawer').querySelector('.el-drawer__close-btn')`)
  await wait(`!document.querySelector('.el-drawer')`,'关闭审核配置返回队列')
  await writeFile(resolve(log,'audit-layout.png'),Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))
  await send('Emulation.setDeviceMetricsOverride', { width: 600, height: 900, deviceScaleFactor: 1, mobile: false })
  assert.ok(await evaluate(`document.documentElement.scrollWidth <= window.innerWidth`), '窄屏不出现页面级横向溢出')
  await writeFile(resolve(log,'audit-narrow.png'),Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))
  await clickElement(`document.querySelector('.queue-entry')`)
  await wait(`document.querySelector('.el-drawer #audit-reason') !== null`, '窄屏点队列打开审核抽屉')
  await click('关闭')
  await wait(`!document.querySelector('.el-drawer')`,'窄屏关闭返回队列')
  await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false })
  await click('查看审核')
  await wait(`document.querySelector('#audit-reason') !== null`, '打开审核详情')
  await writeFile(resolve(log,'audit-detail.png'),Buffer.from((await send('Page.captureScreenshot',{format:'png'})).data,'base64'))
  assert.equal(await evaluate('window.__xss === true'), false)
  assert.equal(await evaluate(`document.querySelectorAll('.el-drawer .images img').length`),3,'完整显示多图及失效图片占位')
  assert.equal(await evaluate(`document.querySelector('.el-drawer .full-content').textContent.length>3900`),true,'详情未截断长正文')
  assert.equal(await evaluate(`Array.from(document.querySelectorAll('.el-drawer .images a')).every(link=>link.target==='_blank' && link.rel.includes('noopener'))`),true,'原图链接可打开并隔离新窗口')
  await click('拒绝')
  await wait(`document.body.textContent.includes('请填写拒绝原因')`, '拒绝必填原因')
  assert.equal(await evaluate('window.__decisions.length'),0)
  await fill('#audit-reason','广告推广')
  await click('拒绝')
  await wait(`window.__decisions.length === 1 && !document.querySelector('#audit-reason')`, '拒绝反馈并关闭')
  assert.deepEqual(await evaluate('window.__decisions[0]'),{approved:false,reason:'广告推广'})
  await click('查看审核')
  await wait(`document.querySelector('#audit-reason') !== null`, '再次打开详情')
  await click('通过')
  await wait(`window.__decisions.length === 2`, '通过提交')
  await wait(`document.querySelector('.el-drawer') === null`, '通过后关闭详情')
  await clickElement(`Array.from(document.querySelectorAll('button')).find(button=>button.textContent.trim()==='查看审核')`)
  await wait(`document.querySelector('#audit-reason') !== null`, '打开失败路径详情')
  await fill('#audit-reason','保留输入😀<script>文本</script>')
  await evaluate('window.__decisionDelay=true;window.__decisionFailure=500')
  await click('拒绝')
  await wait(`typeof window.__finishDecision==='function' && document.querySelector('#audit-reason').disabled`, '延迟提交期间禁用输入')
  assert.equal(await evaluate(`Array.from(document.querySelectorAll('.el-drawer button')).filter(button=>['关闭','拒绝'].includes(button.textContent.trim())).every(button=>button.disabled)`),true)
  await send('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
  await send('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
  assert.equal(await evaluate(`document.querySelector('#audit-reason')!==null`),true,'提交期间Escape不能关闭')
  await click('拒绝')
  assert.equal(await evaluate('window.__decisions.length'),3,'延迟期间不能重复提交')
  await evaluate('window.__finishDecision()')
  await wait(`document.querySelector('.el-drawer [role="alert"]')?.textContent.includes('测试审核失败') && !document.querySelector('#audit-reason').disabled`, '失败恢复操作')
  assert.equal(await evaluate(`document.querySelector('#audit-reason').value`),'保留输入😀<script>文本</script>')
  await evaluate('window.__refreshFail=true')
  await click('拒绝')
  await wait(`document.querySelector('.el-drawer')===null && document.querySelector('.list-footer [role="alert"]')!==null`, '审核成功后刷新失败独立展示')
  assert.equal(await evaluate('window.__decisions.length'),4,'刷新失败不自动重放审批')
  await click('重试加载')
  await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && !document.querySelector('.list-footer [role="alert"]')`, '刷新恢复')
  await evaluate(`Array.from(document.querySelectorAll('button')).find(button=>button.textContent.trim()==='查看审核').focus()`)
  await click('查看审核')
  await wait(`document.querySelector('#audit-reason')!==null && document.querySelector('.el-drawer').contains(document.activeElement)`, '抽屉获得焦点')
  for(let tab=0;tab<10;tab++) {
    await send('Input.dispatchKeyEvent',{type:'keyDown',key:'Tab',code:'Tab',windowsVirtualKeyCode:9})
    await send('Input.dispatchKeyEvent',{type:'keyUp',key:'Tab',code:'Tab',windowsVirtualKeyCode:9})
    assert.equal(await evaluate(`document.querySelector('.el-drawer').contains(document.activeElement)`),true,'Tab焦点保留在抽屉中')
  }
  await send('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
  await send('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27})
  await wait(`document.querySelector('.el-drawer')===null`, 'Escape关闭空闲抽屉')
  await wait(`document.activeElement?.textContent.trim()==='查看审核'`, '关闭恢复触发按钮焦点')
  await clickElement(`Array.from(document.querySelectorAll('.el-pager li.number')).find(item=>item.textContent.trim()==='2')`)
  await wait(`document.querySelectorAll('tbody tr.el-table__row').length === 1`, '末页')
  for (const label of ['待审核','审核中','已通过','未通过','审核异常']) {
    await evaluate(`(() => { const select=document.querySelector('#audit-filter'); select.value=Array.from(select.options).find(option=>option.textContent===${JSON.stringify(label)}).value; select.dispatchEvent(new Event('change',{bubbles:true})); })()`)
    await wait(`document.querySelector('tbody')?.textContent.includes(${JSON.stringify(label)})`, label+'状态筛选')
    await click('查看审核')
    await wait(`document.querySelector('.el-drawer') !== null`, '查看只读审核详情')
    assert.equal(await evaluate(`document.querySelector('#audit-reason') !== null`), false)
    assert.equal(await evaluate(`Array.from(document.querySelectorAll('.el-drawer button')).some(button=>['通过','拒绝'].includes(button.textContent.trim()))`), false)
    await click('关闭')
    await wait(`document.querySelector('.el-drawer') === null`, '关闭只读详情')
  }
  await evaluate(`(() => {const select=document.querySelector('#audit-filter');select.value='PENDING';select.dispatchEvent(new Event('change',{bubbles:true}));})()`)
  await wait(`document.querySelector('tbody')?.textContent.includes('待人工审核')`, '恢复待人工审核')
  await click('查看审核')
  await wait(`document.querySelector('#audit-reason')!==null`, '打开CSRF检查详情')
  await evaluate('window.__decisionFailure=403')
  await click('通过')
  await wait(`document.querySelector('.el-drawer [role="alert"]')?.textContent.includes('测试审核失败')`, '有效会话403不重放写请求')
  assert.equal(await evaluate('window.__decisions.length'),5)
  await evaluate('window.__decisionFailure=403;window.__expired=true')
  await click('通过')
  await wait(`document.querySelector('h1')?.textContent==='管理端登录'`, '失效会话403返回登录')
  assert.equal(await evaluate('window.__decisions.length'),6,'失效后不自动补执行审批')
  for (const [width, height] of [[1920,966],[1280,720],[844,390],[390,844],[320,568]]) {
    await send('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:1,mobile:false})
    assert.ok(await evaluate(`(() => {
      const art = document.querySelector('.login-campus')
      const controls = [...document.querySelectorAll('form input,form button,form [role="alert"]')]
      if (!art || document.documentElement.scrollWidth > innerWidth) return false
      if (getComputedStyle(art, '::before').pointerEvents !== 'none') return false
      const scene = art.getBoundingClientRect()
      return controls.length >= 4 && controls.every(el => {
        const rect = el.getBoundingClientRect()
        const separate = rect.left >= scene.right || rect.top >= scene.bottom
        return separate && rect.left >= 0 && rect.right <= innerWidth && rect.height > 0
      })
    })()`),width+'px 登录控件及失效提示与校园插画分区显示')
  }
  await send('Emulation.setDeviceMetricsOverride',{width:1280,height:900,deviceScaleFactor:1,mobile:false})
  await clickElement(`document.querySelector('button[aria-label="显示密码"]')`)
  assert.equal(await evaluate(`document.querySelector('#admin-password').type`),'text','可查看输入且不提交表单')
  await clickElement(`document.querySelector('button[aria-label="隐藏密码"]')`)
  assert.equal(await evaluate(`document.querySelector('#admin-password').type`),'password','可重新隐藏输入')
  await click('登录')
  assert.equal(await evaluate('window.__logins.length'),0,'空表单不发送登录请求')
  await fill('[name="username"]','  测试管理员  ')
  await fill('[name="password"]',' 密码保留空格 ')
  await evaluate('window.__loginWait=true;window.__loginFail=true;document.querySelector("[name=password]").focus()')
  assert.equal(await evaluate(`document.querySelector('form').checkValidity()`),true,'填写后的登录表单有效')
  await send('Input.dispatchKeyEvent',{type:'keyDown',key:'Enter',code:'Enter',text:'\r',unmodifiedText:'\r',windowsVirtualKeyCode:13,nativeVirtualKeyCode:13})
  await send('Input.dispatchKeyEvent',{type:'keyUp',key:'Enter',code:'Enter',windowsVirtualKeyCode:13})
  await wait(`typeof window.__finishLogin==='function' && document.querySelector('[name="password"]').disabled`, '回车提交并禁用登录')
  await click('正在登录…')
  assert.equal(await evaluate('window.__logins.length'),1,'登录期间不能重复提交')
  assert.deepEqual(await evaluate('window.__logins[0]'),{username:'测试管理员',password:' 密码保留空格 '})
  await evaluate('window.__finishLogin()')
  await wait(`document.querySelector('[role="alert"]')?.textContent.includes('无法连接服务') && !document.querySelector('[name="password"]').disabled`, '断网登录失败恢复')
  await click('登录')
  await wait(`document.querySelector('nav')!==null`, '网络恢复后登录成功')
  await evaluate('window.__logoutFail=true')
  await click('退出登录')
  await wait(`document.querySelector('.page-content [role="alert"]')?.textContent.includes('请求失败')`, '退出失败明确提示')
  assert.equal(await evaluate('document.querySelector("nav")!==null'),true,'退出失败保留登录状态')
  await click('退出登录')
  await wait(`document.querySelector('h1')?.textContent==='管理端登录'`, '再次退出成功')
  assert.equal(await evaluate(`document.querySelector('[name="password"]').value`),'','重新显示登录表单时密码为空')
  assert.equal(runtimeErrors,0)
  console.log('PASS：审核配置与六状态，双栏和抽屉审批，分页和 XSS，延迟禁用、重复提交与失败恢复，键盘焦点，403 会话判断，登录和退出，运行时错误0（模拟接口）')
  await send('Browser.close', {}, null)
} finally {socket?.close();chrome.kill()}
