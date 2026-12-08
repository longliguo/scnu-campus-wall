import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

test('聊天首条显示时间，相邻消息不足五分钟隐藏，达到五分钟重新显示', async () => {
  const source = await readFile(new URL('../src/pages/chat/index.vue', import.meta.url), 'utf8')
  const fn = source.match(/function showMessageTime\([^]*?\n}/)?.[0]
  assert.ok(fn, '页面应定义时间分组规则')
  const code = ts.transpileModule('export ' + fn, { compilerOptions: { module: ts.ModuleKind.ESNext } }).outputText
  const { showMessageTime } = await import('data:text/javascript;base64,' + Buffer.from(code).toString('base64'))
  assert.equal(showMessageTime('2026-12-08T02:00:00Z'), true)
  assert.equal(showMessageTime('2026-12-08T02:00:00Z', '2026-12-08T02:00:00Z'), false)
  assert.equal(showMessageTime('2026-12-08T02:04:59Z', '2026-12-08T02:00:00Z'), false)
  assert.equal(showMessageTime('2026-12-08T02:05:00Z', '2026-12-08T02:00:00Z'), true)
  assert.equal(showMessageTime('2026-12-09T00:02:00Z', '2026-12-08T23:58:00Z'), false)
})
