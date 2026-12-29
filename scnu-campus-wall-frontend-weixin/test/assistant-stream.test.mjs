import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

async function client() {
  const session = { value: 'test-session' }
  let options, receive
  globalThis.assistantClient = {
    session, imageUrl: path => path, request: () => {}, setSession: value => { session.value = value },
  }
  globalThis.uni = {
    request(value) {
      options = value
      return { onChunkReceived(handler) { receive = handler } }
    },
  }
  let source = await readFile(new URL('../src/api/assistant.ts', import.meta.url), 'utf8')
  source = source.replace(/import .* from '.\/client'/, 'const { imageUrl, request, session, setSession } = globalThis.assistantClient')
    .replace(/\/\/ #ifdef H5[\s\S]*?\/\/ #endif/g, '')
  const code = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.ESNext } }).outputText
  const api = await import('data:text/javascript;base64,' + Buffer.from(code).toString('base64') + '#' + Math.random())
  const parts = []
  const pending = api.askAssistant('问题', text => parts.push(text))
  return {
    pending, parts, session, options,
    chunk(text) { receive({ data: new TextEncoder().encode(text).buffer }) },
    finish(statusCode = 200) { options.success({ statusCode, data: '' }) },
  }
}

test('微信分包在请求结束前显示完整片段，中文转义可跨多个包', async () => {
  const stream = await client()
  assert.equal(stream.options.enableChunked, true)
  stream.chunk('data: text:%E4%BD')
  assert.deepEqual(stream.parts, [])
  stream.chunk('%A0%E5%A5%BD\n\n')
  assert.deepEqual(stream.parts, ['你好'])
  let finished = false
  stream.pending.then(() => { finished = true })
  await Promise.resolve()
  assert.equal(finished, false)
  stream.chunk('data: text:%0A%E7%AC%AC%E4%BA%8C%E6%AE%B5\n\ndata: done:\n\n')
  stream.finish()
  await stream.pending
  assert.equal(stream.parts.join(''), '你好\n第二段')
})

test('流式失败和缺少结束帧不能当作成功回答', async () => {
  for (const ending of ['data: failure:%E5%A4%B1%E8%B4%A5\n\n', '']) {
    const stream = await client()
    stream.chunk('data: text:partial\n\n' + ending)
    stream.finish()
    await assert.rejects(stream.pending, /失败|回答中断/)
  }
})

test('助手拒绝空回答、损坏的帧和结束帧之后的内容', async () => {
  for (const data of [
    'data: done:\n\n',
    'data: text:%20%0A\n\ndata: done:\n\n',
    'data: text:%E4%BD\n\ndata: done:\n\n',
    'data: text:partial\n\ndata: invalid:broken\n\ndata: done:\n\n',
    'data: text:partial\n\ndata: done:\n\ndata: text:unexpected\n\n',
    'data: text:partial\n\ndata: done:\n\ndata: text:incomplete',
    'data: failure:\n\ndata: done:\n\n',
  ]) {
    const stream = await client()
    stream.chunk(data)
    stream.finish()
    await assert.rejects(stream.pending, /回答中断/)
  }
})

test('切换用户后忽略原用户的后续分片', async () => {
  const stream = await client()
  stream.session.value = 'another-session'
  stream.chunk('data: text:private\n\ndata: done:\n\n')
  stream.finish()
  await stream.pending
  assert.deepEqual(stream.parts, [])
})

test('失效凭据清除登录状态并报告失败', async () => {
  const stream = await client()
  stream.finish(401)
  await assert.rejects(stream.pending, /登录状态/)
  assert.equal(stream.session.value, '')
})
