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
    if (message.method === 'Runtime.bindingCalled' && message.params.name === '__reportRealAuxError') runtimeErrors++
    if (message.method === 'Page.javascriptDialogOpening') void send('Page.handleJavaScriptDialog', { accept: true })
  })
  const target = await send('Target.createTarget', { url: 'about:blank' })
  sessionId = (await send('Target.attachToTarget', { targetId: target.targetId, flatten: true })).sessionId
  await send('Page.enable')
  await send('Runtime.enable')
  await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false })
  const evaluate = async (expression, targetSession = sessionId) => {
    const result = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true }, targetSession)
    if (result.exceptionDetails) throw new Error('页面测试脚本执行失败')
    return result.result.value
  }
  const wait = async (expression, description, targetSession = sessionId) => {
    const deadline = Date.now() + 20000
    while (Date.now() < deadline) {
      if (await evaluate(expression, targetSession)) return
      await new Promise(accept => setTimeout(accept, 100))
    }
    throw new Error('等待失败：' + description)
  }
  const clickElement = async (expression, targetSession = sessionId) => {
    const clicked = await evaluate(`(() => { const element = ${expression}; if (!element) return false; element.click(); return true; })()`,targetSession)
    assert.ok(clicked, '操作按钮应存在')
  }
  const click = (text, targetSession = sessionId) => clickElement(`Array.from(document.querySelectorAll('button')).find(button => button.textContent.trim() === ${JSON.stringify(text)})`,targetSession)
  const fill = (selector, value, targetSession = sessionId) => evaluate(`(() => { const input = document.querySelector(${JSON.stringify(selector)}); input.value = ${JSON.stringify(value)}; input.dispatchEvent(new Event('input', {bubbles:true})); input.dispatchEvent(new Event('change', {bubbles:true})); })()`,targetSession)
  const reloadPage = async () => {
    const previous = await evaluate('window.__testDocumentId');
    await send('Page.reload');
    await wait(`typeof window.__testDocumentId==='string' && window.__testDocumentId!==${JSON.stringify(previous)}`,'刷新完成且进入新文档');
  }
  await send('Page.addScriptToEvaluateOnNewDocument',{source:`
    window.__testDocumentId=crypto.randomUUID();window.__windowErrors=[];window.__phase='初始加载';
    window.addEventListener('error',event=>{if(typeof event.message==='string')window.__windowErrors.push({message:event.message.includes('ResizeObserver')?'ResizeObserver通知未交付':'JS错误',phase:window.__phase});});
    window.addEventListener('unhandledrejection',()=>window.__windowErrors.push({message:'未处理Promise拒绝',phase:window.__phase}));
  `});
  assert.ok(process.env.ADMIN_TEST_USERNAME && process.env.ADMIN_TEST_PASSWORD,'需使用专用临时管理员');
  await send('Page.navigate',{url:process.env.TEST_ORIGIN});
  await wait(`document.querySelector('h1')?.textContent==='管理端登录'`,'真实环境登录页面');
  await fill('[name="username"]',process.env.ADMIN_TEST_USERNAME);
  await fill('[name="password"]',process.env.ADMIN_TEST_PASSWORD);
  await click('登录');
  await wait(`document.querySelector('nav')!==null`,'真实管理员登录成功');
  if(process.env.ADMIN_TEST_POST_ID) {
    const postId=process.env.ADMIN_TEST_POST_ID;
    const marker=process.env.ADMIN_TEST_POST_MARKER;
    const token=process.env.ADMIN_TEST_USER_TOKEN;
    assert.ok(marker && token,'写入测试必须具备专用投稿与专用用户会话');
    const ownRecords=()=>evaluate(`fetch('/api/v1/me/post-records',{headers:{Authorization:'Bearer '+${JSON.stringify(token)}}}).then(response=>{if(!response.ok)throw new Error('专用用户读取失败');return response.json()})`);
    assert.equal(await evaluate(`fetch('/api/v1/posts/'+${JSON.stringify(postId)}).then(response=>response.status)`),404,'待审帖不能公开读取');
    assert.equal((await ownRecords()).items.find(item=>item.post.id===postId)?.status,'PENDING','本人页面接口显示待审');
    await click('内容审核');
    await wait(`Array.from(document.querySelectorAll('tbody tr')).some(row=>row.textContent.includes(${JSON.stringify(marker)}))`,'真实待审投稿进入管理列表');
    await clickElement(`Array.from(document.querySelectorAll('tbody tr')).find(row=>row.textContent.includes(${JSON.stringify(marker)})).querySelector('button')`);
    await wait(`document.querySelector('#audit-reason')!==null`,'打开真实投稿审核详情');
    assert.ok(process.env.ADMIN_TEST_SECOND_USERNAME && process.env.ADMIN_TEST_SECOND_PASSWORD,'竞争审批必须使用另一个专用管理员');
    const isolated=await send('Target.createBrowserContext',{},null);
    const competingTarget=await send('Target.createTarget',{url:'about:blank',browserContextId:isolated.browserContextId},null);
    const competing=(await send('Target.attachToTarget',{targetId:competingTarget.targetId,flatten:true},null)).sessionId;
    await send('Page.enable',{},competing);
    await send('Runtime.enable',{},competing);
    await send('Runtime.addBinding',{name:'__reportRealAuxError'},competing);
    await send('Page.addScriptToEvaluateOnNewDocument',{source:`
      window.addEventListener('error',event=>{if(typeof event.message==='string')window.__reportRealAuxError('error')});
      window.addEventListener('unhandledrejection',()=>window.__reportRealAuxError('rejection'));
    `},competing);
    await send('Page.navigate',{url:process.env.TEST_ORIGIN+'/#audits'},competing);
    await wait(`document.querySelector('h1')?.textContent==='管理端登录'`,'独立管理员登录页面',competing);
    await fill('[name="username"]',process.env.ADMIN_TEST_SECOND_USERNAME,competing);
    await fill('[name="password"]',process.env.ADMIN_TEST_SECOND_PASSWORD,competing);
    await click('登录',competing);
    await wait(`Array.from(document.querySelectorAll('tbody tr')).some(row=>row.textContent.includes(${JSON.stringify(marker)}))`,'另一管理员读取同一待审稿',competing);
    await clickElement(`Array.from(document.querySelectorAll('tbody tr')).find(row=>row.textContent.includes(${JSON.stringify(marker)})).querySelector('button')`,competing);
    await wait(`document.querySelector('#audit-reason')!==null`,'另一管理员打开审批',competing);
    await click('通过',competing);
    await wait(`document.querySelector('.el-drawer')===null && document.body.textContent.includes('审核已通过')`,'另一管理员真实页面先批准',competing);
    await evaluate(`window.__staleDecisions=0;window.__staleBaseFetch=window.fetch.bind(window);window.fetch=(url,options={})=>{if(String(url).includes('/decision'))window.__staleDecisions++;return window.__staleBaseFetch(url,options)}`);
    await click('通过');
    await wait(`window.__staleDecisions===1 && document.querySelector('.el-drawer [role="alert"]')?.textContent.includes('该记录已处理') && !document.querySelector('#audit-reason').disabled`,'旧详情提交明确提示状态已变');
    await fill('#audit-reason','旧详情尝试拒绝');
    await click('拒绝');
    await wait(`window.__staleDecisions===2 && document.querySelector('.el-drawer [role="alert"]')?.textContent.includes('该记录已处理') && !document.querySelector('#audit-reason').disabled`,'旧详情不能覆盖已批准结果');
    await click('关闭');
    await wait(`document.querySelector('.el-drawer')===null`,'关闭过期审批详情');
    await evaluate(`document.querySelector('#audit-filter').dispatchEvent(new Event('change',{bubbles:true}))`);
    await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && !Array.from(document.querySelectorAll('tbody tr')).some(row=>row.textContent.includes(${JSON.stringify(marker)}))`,'刷新移除已处理稿件');
    await send('Target.disposeBrowserContext',{browserContextId:isolated.browserContextId},null);
    assert.equal(await evaluate(`fetch('/api/v1/posts/'+${JSON.stringify(postId)}).then(response=>response.status)`),200,'批准后公共详情可见');
    const approved=(await ownRecords()).items.filter(item=>item.post.id===postId);
    assert.equal(approved.length,1,'批准沿用原帖且不重复创建');
    assert.equal(approved[0].status,'APPROVED','本人页面接口同步为已通过');
    await click('帖子管理');
    await wait(`document.querySelector('[name="keyword"]')!==null`,'打开真实帖子管理');
    await fill('[name="keyword"]',postId);
    await click('查询');
    await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && document.querySelectorAll('tbody tr.el-table__row').length===1`,'只操作专用测试帖子');
    let deletionResponses=0;
    const intercept=async event=>{
      const packet=JSON.parse(event.data);
      if(packet.method!=='Fetch.requestPaused')return;
      const {requestId,request,responseStatusCode}=packet.params;
      if(request.method==='DELETE' && responseStatusCode===204) {
        deletionResponses++;
        await send('Fetch.failRequest',{requestId,errorReason:'ConnectionReset'});
      } else await send('Fetch.continueRequest',{requestId});
    };
    socket.addEventListener('message',intercept);
    await send('Fetch.enable',{patterns:[{urlPattern:'*/api/admin/v1/posts/'+postId,requestStage:'Response'}]});
    await click('删除');
    await wait(`document.querySelector('.el-message-box')!==null`,'真实删除确认');
    await clickElement(`document.querySelector('.el-message-box__btns .el-button--primary')`);
    await wait(`document.querySelector('.page-content [role="alert"]')?.textContent.includes('无法连接服务')`,'后端提交成功但响应丢失时明确提示');
    await send('Fetch.disable');
    socket.removeEventListener('message',intercept);
    assert.equal(deletionResponses,1,'响应丢失不自动重放删除');
    await click('查询');
    await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && document.querySelectorAll('tbody tr.el-table__row').length===0`,'刷新确认服务端已删除');
    assert.equal(await evaluate(`fetch('/api/v1/posts/'+${JSON.stringify(postId)}).then(response=>response.status)`),404,'删除后公共详情不可见');
    assert.equal((await ownRecords()).items.some(item=>item.post.id===postId),false,'本人列表不暴露已删除正文');
    assert.equal(deletionResponses,1);
    console.log('PASS：双管理员独立真实页面先批准与旧详情冲突，结果不覆盖，公共详情与本人状态同步；删除提交后实际丢失响应，不重放，刷新核实删除');
  }
  for(const title of ['内容审核','举报处理','帖子管理','评论管理','用户管理','分类管理','反馈管理']) {
    await evaluate(`window.__phase=${JSON.stringify(title)}`);
    await click(title);
    await wait(`document.querySelector('h1')?.textContent===${JSON.stringify(title)} && !Array.from(document.querySelectorAll('[aria-busy]')).some(element=>element.getAttribute('aria-busy')==='true')`,title+'真实页面加载');
    await wait(`!document.querySelector('.list-footer [role="status"]')`,title+'列表加载结束');
    assert.equal(await evaluate(`document.querySelector('.page-content [role="alert"]')===null`),true,title+'无接口错误');
    if(['帖子管理','评论管理','用户管理'].includes(title)) {
      await fill('[name="keyword"]','中文😀搜索-'+crypto.randomUUID());
      await click('查询');
      await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false' && document.querySelectorAll('tbody tr.el-table__row').length===0`,title+'真实中文与Emoji查询为空');
      assert.equal(await evaluate(`document.querySelector('.page-content [role="alert"]')===null`),true,title+'中文查询无接口异常');
      await fill('[name="keyword"]','');
      await click('查询');
      await wait(`document.querySelector('.list-footer')?.getAttribute('aria-busy')==='false'`,title+'空关键词恢复');
    }
    assert.equal(await evaluate(`document.documentElement.scrollWidth<=document.documentElement.clientWidth`),true,title+'桌面无横向溢出');
    for(const width of [600,390,1280]) {
      await evaluate(`window.__phase=${JSON.stringify(title)}+'宽度${width}'`);
      await send('Emulation.setDeviceMetricsOverride',{width,height:900,deviceScaleFactor:1,mobile:false});
      await evaluate(`new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))`);
      assert.equal(await evaluate(`document.documentElement.scrollWidth<=document.documentElement.clientWidth`),true,title+'宽度'+width+'无横向溢出');
    }
    if(title==='分类管理') {
      await click('编辑');
      await wait(`document.querySelector('.el-drawer')!==null`,'打开分类抽屉只读核对');
      await send('Emulation.setDeviceMetricsOverride',{width:390,height:900,deviceScaleFactor:1,mobile:false});
      await evaluate(`new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))`);
      try {
        await wait(`(()=>{const rect=document.querySelector('.el-drawer').getBoundingClientRect();return rect.left>=-1&&rect.right<=document.documentElement.clientWidth+1})()`,'窄屏抽屉动画结束后完整位于可见区域');
      } catch(error) {
        console.error(await evaluate(`JSON.stringify({left:document.querySelector('.el-drawer').getBoundingClientRect().left,right:document.querySelector('.el-drawer').getBoundingClientRect().right,width:document.querySelector('.el-drawer').getBoundingClientRect().width,viewport:document.documentElement.clientWidth})`));
        throw error;
      }
      await click('取消');
      await wait(`document.querySelector('.el-drawer')===null`,'取消分类编辑不写入');
      await send('Emulation.setDeviceMetricsOverride',{width:1280,height:900,deviceScaleFactor:1,mobile:false});
    }
  }
  await evaluate(`new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))`);
  const layoutErrors=await evaluate('window.__windowErrors');
  if(layoutErrors.length)console.error(JSON.stringify(layoutErrors));
  assert.equal(layoutErrors.length,0,'真实页面window.error及Promise拒绝');
  await reloadPage();
  await wait(`document.querySelector('nav')!==null && document.querySelector('h1')?.textContent==='反馈管理'`,'刷新恢复真实身份与当前页面');
  const secondTab = await send('Target.createTarget',{url:'about:blank'});
  const secondSession = (await send('Target.attachToTarget',{targetId:secondTab.targetId,flatten:true})).sessionId;
  await send('Runtime.enable',{},secondSession);
  await send('Page.enable',{},secondSession);
  await send('Page.navigate',{url:process.env.TEST_ORIGIN+'/#posts'},secondSession);
  await wait(`document.querySelector('nav')!==null && document.querySelector('h1')?.textContent==='帖子管理'`,'第二个真实标签页共享登录会话',secondSession);
  await click('退出登录');
  await wait(`document.querySelector('h1')?.textContent==='管理端登录'`,'真实退出返回登录');
  await evaluate(`Array.from(document.querySelectorAll('nav button')).find(button=>button.textContent.trim()==='用户管理').click()`,secondSession);
  await wait(`document.querySelector('h1')?.textContent==='管理端登录'`,'另一标签页下一次管理请求被拒绝并返回登录',secondSession);
  await reloadPage();
  await wait(`document.querySelector('h1')?.textContent==='管理端登录'`,'退出后刷新不能恢复身份');
  assert.equal(runtimeErrors,0,'真实环境浏览器运行时错误');
  console.log('PASS：真实后端与数据库登录、七个管理页面渲染及读取、刷新恢复会话、退出及刷新失效、双标签页退出联动；运行时错误0（'+(process.env.ADMIN_TEST_POST_ID?'仅写专用测试数据':'只读业务数据')+'）');
  await send('Browser.close',{},null);
} finally {socket?.close();chrome.kill()}
