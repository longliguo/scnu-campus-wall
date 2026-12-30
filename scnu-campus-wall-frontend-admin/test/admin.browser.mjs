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
    await evaluate(`(() => { const element = ${expression}; element?.scrollIntoView({block:'center'}); })()`)
    await wait(`(async () => { const element = ${expression}; if (!element || element.disabled || element.getAttribute('aria-disabled') === 'true') return false; const before = element.getBoundingClientRect(); await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve))); const rect = element.getBoundingClientRect(); if (Math.abs(rect.x-before.x)>.5 || Math.abs(rect.y-before.y)>.5 || Math.abs(rect.width-before.width)>.5 || Math.abs(rect.height-before.height)>.5) return false; const target = document.elementFromPoint(rect.x+rect.width/2,rect.y+rect.height/2); return element === target || element.contains(target); })()`, '操作目标布局稳定且未被遮罩遮挡')
    const point = await evaluate(`(() => { const element = ${expression}; if (!element) return null; const rect = element.getBoundingClientRect(); return {x:rect.x+rect.width/2,y:rect.y+rect.height/2}; })()`)
    assert.ok(point, '操作按钮应存在')
    await send('Input.dispatchMouseEvent', { type: 'mousePressed', ...point, button: 'left', clickCount: 1 })
    await send('Input.dispatchMouseEvent', { type: 'mouseReleased', ...point, button: 'left', clickCount: 1 })
  }
  const click = text => clickElement(`Array.from(document.querySelectorAll('button')).find(button => button.textContent.trim() === ${JSON.stringify(text)})`)
  const fill = (selector, value) => evaluate(`(() => { const input = document.querySelector(${JSON.stringify(selector)}); input.value = ${JSON.stringify(value)}; input.dispatchEvent(new Event('input', {bubbles:true})); input.dispatchEvent(new Event('change', {bubbles:true})); })()`)
  const key = async (name, code) => {
    await send('Input.dispatchKeyEvent',{type:'keyDown',key:name,code:name,windowsVirtualKeyCode:code});
    await send('Input.dispatchKeyEvent',{type:'keyUp',key:name,code:name,windowsVirtualKeyCode:code});
  }
  const drawerKeyboard = async opener => {
    await evaluate(`window.__drawerOpener=${opener}`);
    await wait(`document.querySelector('.el-drawer')?.contains(document.activeElement)`, '抽屉获得焦点');
    for(let index=0;index<8;index++) {
      await key('Tab',9);
      assert.equal(await evaluate(`document.querySelector('.el-drawer').contains(document.activeElement)`),true,'Tab焦点不越出抽屉');
    }
    await key('Escape',27);
    await wait(`document.querySelector('.el-drawer')===null`,'Escape关闭空闲抽屉');
    await wait(`document.activeElement===window.__drawerOpener`,'关闭恢复原操作按钮焦点');
    await clickElement(opener);
    await wait(`document.querySelector('.el-drawer')!==null`,'重开抽屉');
  }
  const delayedFailure = async (label, selector) => {
    const before=await evaluate(`document.querySelector(${JSON.stringify(selector)}).value`);
    await evaluate('window.__failNextWrite=true;window.__failedWrites=0;window.__releaseFailedWrite=null');
    await click(label);
    await wait(`typeof window.__releaseFailedWrite==='function' && document.querySelector(${JSON.stringify(selector)}).disabled`,'提交期间禁用输入');
    assert.equal(await evaluate(`Array.from(document.querySelectorAll('.el-drawer button')).every(button=>button.disabled)`),true,'提交期间关闭和其他操作禁用');
    await key('Escape',27);
    assert.equal(await evaluate(`document.querySelector('.el-drawer')!==null`),true,'提交期间Escape不能关闭');
    await evaluate('window.__releaseFailedWrite()');
    await wait(`document.querySelector('.el-drawer [role="alert"]')?.textContent.includes('测试提交失败') && !document.querySelector(${JSON.stringify(selector)}).disabled`,'失败显示原因并恢复操作');
    assert.equal(await evaluate(`document.querySelector(${JSON.stringify(selector)}).value`),before,'失败保留输入');
    assert.equal(await evaluate('window.__failedWrites'),1,'失败不自动重放');
  }
  await send('Page.addScriptToEvaluateOnNewDocument',{source:`
    const originalFetch=window.fetch.bind(window);
    window.fetch=async(url,options={})=>{
      if(window.__failNextWrite && options.method && options.method!=='GET'){
        window.__failNextWrite=false;window.__failedWrites++;
        await new Promise(resolve=>window.__releaseFailedWrite=resolve);
        return new Response(JSON.stringify({message:'测试提交失败'}),{status:500,headers:{'Content-Type':'application/json'}});
      }
      return originalFetch(url,options);
    };
  `});
  await send('Page.navigate', { url: process.env.ADMIN_TEST_URL || 'http://127.0.0.1:5174' })
  await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '显示登录表单')
  assert.equal(await evaluate(`document.querySelector('input[name="password"]')?.type`), 'password')
  assert.equal(await evaluate(`document.querySelector('.login-card .el-input') !== null`), true, '登录表单应使用 Element Plus 输入组件')
  if (!process.argv.includes('--smoke')) {
    assert.ok(process.env.ADMIN_TEST_PASSWORD, '需通过环境变量提供测试账号密码')
    await fill('[name="username"]', 'operator')
    await fill('[name="password"]', process.env.ADMIN_TEST_PASSWORD)
    await click('登录')
    await wait(`document.querySelector('h1')?.textContent === '举报处理' && document.querySelectorAll('tbody tr.el-table__row').length === 1`, '登录后加载举报')
    assert.equal(await evaluate(`document.body.textContent.includes('社区管理工作台') || document.body.textContent.includes('南海校区 · 社区管理')`), false)
    assert.equal(await evaluate(`new Set(Array.from(document.querySelectorAll('nav .el-button')).map(button => button.getBoundingClientRect().left)).size`), 1, '平级菜单左边缘应一致')
    await click('处理')
    await wait(`document.querySelector('.el-drawer[role="dialog"]') !== null`, '打开举报处理')
    await drawerKeyboard(`Array.from(document.querySelectorAll('tbody button')).find(button=>button.textContent.trim()==='处理')`)
    await fill('[name="processingReason"]', '浏览器测试核实成立')
    await delayedFailure('确认处理','[name="processingReason"]')
    await click('确认处理')
    await wait(`!document.querySelector('.el-drawer[role="dialog"]') && document.body.textContent.includes('举报已处理')`, '完成举报处理')
    await click('帖子管理')
    await wait(`document.querySelector('h1')?.textContent === '帖子管理' && document.querySelectorAll('tbody tr.el-table__row').length >= 20`, '帖子首屏')
    await evaluate('const scrollArea=document.querySelector(".page-content");scrollArea.scrollTop=scrollArea.scrollHeight')
    await wait('scrollArea.scrollTop > 0', '滚到工作区底部')
    await new Promise(resolve => setTimeout(resolve, 250))
    assert.equal(await evaluate(`document.querySelectorAll('tbody tr.el-table__row').length`), 20, '滚动不应追加数据')
    await clickElement(`Array.from(document.querySelectorAll('.el-pager li.number')).find(item => item.textContent.trim() === '3')`)
    await wait(`document.querySelectorAll('tbody tr.el-table__row').length === 6`, '直接跳至帖子末页')
    await clickElement(`Array.from(document.querySelectorAll('.el-pager li.number')).find(item => item.textContent.trim() === '1')`)
    await wait(`document.querySelectorAll('tbody tr.el-table__row').length === 20`, '返回帖子第一页')
    assert.equal(await evaluate(`window.__adminXss === true`), false)
    await clickElement(`document.querySelector('tbody tr.el-table__row button')`)
    await wait(`document.querySelector('.el-drawer[role="dialog"]') !== null`, '查看内容详情')
    assert.equal(await evaluate(`document.querySelector('.el-drawer')?.textContent.includes('<img')`), true)
    await click('关闭')
    await wait(`document.querySelector('.el-drawer[role="dialog"]') === null`, '关闭内容详情')
    await evaluate('scrollArea.scrollTo(0,0)')
    await wait('scrollArea.scrollTop === 0', '返回列表顶部')
    const screenshot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'admin-page.png'), Buffer.from(screenshot.data, 'base64'))
    await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: false })
    assert.equal(await evaluate('document.documentElement.scrollWidth <= document.documentElement.clientWidth'), true, '已登录列表在窄屏不应撑开页面')
    const mobileScreenshot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'admin-mobile.png'), Buffer.from(mobileScreenshot.data, 'base64'))
    await clickElement(`document.querySelector('tbody tr.el-table__row button')`)
    await wait(`document.querySelector('.el-drawer[role="dialog"]') !== null`, '窄屏打开详情抽屉')
    assert.equal(await evaluate(`document.querySelector('.el-drawer').getBoundingClientRect().width <= 390`), true)
    await click('关闭')
    await wait(`!document.querySelector('.el-drawer[role="dialog"]')`, '窄屏关闭详情抽屉')
    await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false })
    const beforeCancel = await evaluate(`document.querySelectorAll('tbody tr.el-table__row').length`)
    await clickElement(`document.querySelector('tbody tr.el-table__row button[data-action="remove"]')`)
    await wait(`document.querySelector('.el-message-box') !== null`, '删除前显示确认框')
    await click('取消')
    await wait(`document.querySelector('.el-message-box') === null`, '取消关闭确认框')
    assert.equal(await evaluate(`document.querySelectorAll('tbody tr.el-table__row').length`), beforeCancel)
    const removedId = await evaluate(`document.querySelector('tbody tr.el-table__row button[data-action="remove"]').dataset.id`)
    await clickElement(`document.querySelector('tbody tr.el-table__row button[data-action="remove"]')`)
    await wait(`document.querySelector('.el-message-box') !== null`, '显示组件确认框')
    await click('确认')
    await wait(`document.body.textContent.includes('内容已删除')`, '删除帖子反馈')
    await wait(`!document.querySelector('.el-overlay') && document.querySelector('.list-footer')?.getAttribute('aria-busy') === 'false'`, '删除后确认框关闭且列表刷新完成')
    await fill('[name="keyword"]', removedId)
    await click('查询')
    await wait(`document.querySelector('.empty-state h3')?.innerText==='未找到匹配的帖子' && !document.querySelector('tbody tr.el-table__row')`, '已删除帖子不再展示')
    await click('评论管理')
    await wait(`document.querySelector('h1')?.textContent === '评论管理' && document.querySelectorAll('tbody tr.el-table__row').length === 2`, '评论列表')
    await clickElement(`document.querySelector('tbody tr.el-table__row button[data-action="remove"]')`)
    await wait(`document.querySelector('.el-message-box') !== null`, '显示组件确认框')
    await click('确认')
    await wait(`document.querySelectorAll('tbody tr.el-table__row').length === 1`, '删除评论')
    await click('用户管理')
    await wait(`document.querySelector('h1')?.textContent === '用户管理' && document.querySelectorAll('tbody tr.el-table__row').length === 2`, '用户列表')
    await click('封禁')
    await wait(`document.querySelector('.el-message-box') !== null`, '显示组件确认框')
    await click('确认')
    await wait(`document.querySelector('tbody')?.textContent.includes('已封禁') && Array.from(document.querySelectorAll('tbody button')).some(button => button.textContent.trim() === '解封' && !button.disabled)`, '封禁成功且列表刷新完成')
    await click('解封')
    await wait(`document.querySelector('.el-message-box') !== null`, '显示组件确认框')
    await click('确认')
    await wait(`document.querySelectorAll('tbody tr.el-table__row').length === 2 && !document.querySelector('tbody')?.textContent.includes('已封禁') && Array.from(document.querySelectorAll('tbody button')).some(button => button.textContent.trim() === '封禁' && !button.disabled)`, '解封成功且列表刷新完成')
    await click('分类管理')
    await wait(`document.querySelector('h1')?.textContent === '分类管理' && document.querySelectorAll('tbody tr.el-table__row').length === 7`, '分类列表')
    await click('新增分类')
    await wait(`document.querySelector('[name="categoryCode"]') !== null`, '新增分类表单')
    await drawerKeyboard(`Array.from(document.querySelectorAll('button')).find(button=>button.textContent.trim()==='新增分类')`)
    await fill('[name="categoryCode"]', 'INVALID')
    await fill('[name="categoryLabel"]', '浏览器分类')
    await fill('[name="sortOrder"]', '1')
    await click('保存分类')
    await wait(`document.querySelector('.el-drawer .error')?.textContent.includes('分类代码须')`, '非法分类代码显示服务端校验错误')
    await fill('[name="categoryCode"]', 'browser_test')
    await delayedFailure('保存分类','[name="categoryLabel"]')
    await click('保存分类')
    await wait(`!document.querySelector('.el-drawer[role="dialog"]') && document.querySelector('tbody tr')?.textContent.includes('浏览器分类')`, '分类保存并排序到首行')
    await clickElement(`document.querySelector('tbody tr button')`)
    await wait(`document.querySelector('[name="categoryLabel"]') !== null`, '编辑分类')
    assert.equal(await evaluate(`document.querySelector('[name="categoryCode"]').disabled`), true)
    await fill('[name="categoryLabel"]', '修改后的分类')
    await fill('[name="categoryPublishable"]', 'false')
    await click('保存分类')
    await wait(`!document.querySelector('.el-drawer[role="dialog"]') && document.querySelector('tbody tr')?.textContent.includes('修改后的分类') && document.querySelector('tbody tr')?.textContent.includes('不允许')`, '编辑和修改发布资格')
    await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: false })
    assert.equal(await evaluate('document.documentElement.scrollWidth <= document.documentElement.clientWidth'), true, '分类页面窄屏布局')
    const categoryShot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'admin-categories-mobile.png'), Buffer.from(categoryShot.data, 'base64'))
    await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false })
    await click('反馈管理')
    await wait(`document.querySelector('h1')?.textContent === '反馈管理' && document.querySelectorAll('tbody tr.el-table__row').length >= 20`, '反馈首屏')
    await clickElement(`Array.from(document.querySelectorAll('.el-pager li.number')).find(item => item.textContent.trim() === '2')`)
    await wait(`document.querySelector('.el-pager li.is-active')?.textContent === '2' && document.querySelectorAll('tbody tr.el-table__row').length === 20`, '反馈第二页替换当前页')
    await clickElement(`Array.from(document.querySelectorAll('.el-pager li.number')).find(item => item.textContent.trim() === '3')`)
    await wait(`document.querySelectorAll('tbody tr.el-table__row').length === 5`, '反馈末页')
    await clickElement(`document.querySelector('tbody tr button')`)
    await wait(`document.querySelector('[name="processingRemark"]') !== null`, '反馈详情')
    await drawerKeyboard(`document.querySelector('tbody tr button')`)
    await fill('[name="processingRemark"]', '浏览器验证已处理')
    await delayedFailure('确认处理','[name="processingRemark"]')
    await click('确认处理')
    await wait(`!document.querySelector('.el-drawer[role="dialog"]') && document.body.textContent.includes('反馈已处理')`, '反馈处理成功')
    await wait(`document.querySelector('.el-message') === null`, '成功提示自动消失')
    await fill('#feedback-filter', 'processed')
    await wait(`document.querySelectorAll('tbody tr.el-table__row').length === 1`, '筛选已处理反馈')
    await click('详情')
    await wait(`document.querySelector('.el-drawer')?.textContent.includes('浏览器验证已处理')`, '回看处理备注')
    assert.equal(await evaluate(`document.querySelector('.el-drawer')?.textContent.includes('修改时间：')`), true, '反馈直接展示修改时间')
    assert.equal(await evaluate(`document.querySelector('[name="processingRemark"]') === null`), true)
    await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: false })
    await wait(`document.querySelector('.el-drawer').getBoundingClientRect().width <= 390`, '反馈抽屉完成窄屏布局')
    assert.equal(await evaluate('document.documentElement.scrollWidth <= document.documentElement.clientWidth'), true, '反馈页面窄屏布局')
    assert.equal(await evaluate(`document.querySelector('.el-drawer').getBoundingClientRect().width <= 390`), true, '反馈抽屉适配窄屏')
    const feedbackShot = await send('Page.captureScreenshot', { format: 'png' })
    await writeFile(resolve(log, 'admin-feedback-mobile.png'), Buffer.from(feedbackShot.data, 'base64'))
    await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 900, deviceScaleFactor: 1, mobile: false })
    await click('关闭')
    await wait(`!document.querySelector('.el-drawer[role="dialog"]')`, '关闭反馈详情')
    await click('用户管理')
    await wait(`document.querySelector('h1')?.textContent === '用户管理' && document.querySelectorAll('tbody tr.el-table__row').length === 2`, '返回用户列表')
    await send('Network.clearBrowserCookies')
    await click('封禁')
    await wait(`document.querySelector('.el-message-box') !== null`, '过期会话先确认操作')
    await click('确认')
    await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '过期会话首次写请求回到登录')
    await wait(`!document.querySelector('.el-overlay')`, '确认框遮罩完成关闭')
    await fill('[name="username"]', 'operator')
    await fill('[name="password"]', process.env.ADMIN_TEST_PASSWORD)
    await click('登录')
    await wait(`document.querySelector('h1')?.textContent === '用户管理' && document.querySelectorAll('tbody tr.el-table__row').length === 2`, '重新登录')
    assert.equal(await evaluate(`document.querySelector('tbody')?.textContent.includes('已封禁')`), false)
    await click('退出登录')
    await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '退出后返回登录')
    await send('Page.reload')
    await wait(`document.querySelector('h1')?.textContent === '管理端登录'`, '退出会话失效')
  }
  await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 1, mobile: false })
  assert.equal(await evaluate('document.documentElement.scrollWidth <= document.documentElement.clientWidth'), true)
  assert.equal(runtimeErrors, 0, '浏览器运行时错误应为零')
  console.log('PASS：登录渲染、桌面与窄屏布局' + (process.argv.includes('--smoke') ? '' : '、真实接口业务交互、分页、删除、举报、封禁解封、分类管理、反馈处理及退出；运行时错误 0'))
  await send('Browser.close', {}, null)
} finally {
  socket?.close()
  chrome.kill()
}
