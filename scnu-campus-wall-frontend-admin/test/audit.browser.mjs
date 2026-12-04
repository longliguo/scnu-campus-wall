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
    const clicked = await evaluate(`(() => { const element = ${expression}; if (!element) return false; element.click(); return true; })()`)
    assert.ok(clicked, '操作按钮应存在')
  }
  const click = text => clickElement(`Array.from(document.querySelectorAll('button')).find(button => button.textContent.trim() === ${JSON.stringify(text)})`)
  const fill = (selector, value) => evaluate(`(() => { const input = document.querySelector(${JSON.stringify(selector)}); input.value = ${JSON.stringify(value)}; input.dispatchEvent(new Event('input', {bubbles:true})); input.dispatchEvent(new Event('change', {bubbles:true})); })()`)
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `
    window.__decisions = [];
    window.__settings = JSON.parse(sessionStorage.getItem('audit-settings-fixture') || '{"aliyunEnabled":true,"bailianEnabled":false,"aliyunConfigured":true,"bailianConfigured":false}');
    window.__settingsSaves = [];
    const rows = Array.from({length:21},(_,i)=>({id:'audit-'+i,scene:'POST',authorId:'test-user',text:i===0?'<img src=x onerror="window.__xss=true">':'审核样本'+i,images:[],status:'PENDING',reason:'',createdAt:'2026-12-02T00:00:00Z'}));
    window.fetch = async (url,options={}) => {
      let body;
      if(String(url).includes('/csrf')) body={headerName:'X-CSRF',token:'test-only'};
      else if(String(url).includes('/me')) body={username:'test-operator'};
      else if(String(url).endsWith('/audits/settings')) {if(options.method==='PUT'){if(window.__settingsFail){window.__settingsFail=false;return new Response(JSON.stringify({message:'测试保存失败'}),{status:500,headers:{'Content-Type':'application/json'}});}const value=JSON.parse(options.body);window.__settingsSaves.push(value);Object.assign(window.__settings,value);sessionStorage.setItem('audit-settings-fixture',JSON.stringify(window.__settings));}body=window.__settings;}
      else if(String(url).includes('/audits/pages')) {const page=Number(new URL(String(url),location.origin).searchParams.get('page'));const status=new URL(String(url),location.origin).searchParams.get('status')||'PENDING';body={items:rows.slice((page-1)*20,page*20).map(row=>({...row,status})),total:rows.length};}
      else if(String(url).includes('/decision')) {window.__decisions.push(JSON.parse(options.body));body={};}
      else body={items:[],total:0};
      return new Response(JSON.stringify(body),{status:200,headers:{'Content-Type':'application/json'}});
    };
  ` })
  await send('Page.navigate', {url:(process.env.TEST_ORIGIN || 'http://127.0.0.1:5174')+'/#audits'})
  await wait(`document.querySelector('h1')?.textContent === '内容审核' && document.querySelectorAll('tbody tr.el-table__row').length === 20`, '显示待审核首屏')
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
  await send('Page.reload')
  await wait(`window.__settingsSaves?.length === 0 && document.querySelector('#aliyun-audit-enabled')?.checked === false && document.querySelector('fieldset')?.disabled === false`, '重新加载后保留已保存的开关')
  assert.equal(await evaluate(`document.querySelector('#bailian-audit-enabled').checked`), false)
  await click('查看审核')
  await wait(`document.querySelector('#audit-reason') !== null`, '打开审核详情')
  assert.equal(await evaluate('window.__xss === true'), false)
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
  assert.equal(runtimeErrors,0)
  console.log('PASS：审核开关独立保存、刷新持久化、失败保留输入；六种状态筛选与只读详情、人工审核页面渲染、拒绝必填、通过拒绝请求、分页、XSS转义；运行时错误0（模拟接口）')
  await send('Browser.close', {}, null)
} finally {socket?.close();chrome.kill()}
