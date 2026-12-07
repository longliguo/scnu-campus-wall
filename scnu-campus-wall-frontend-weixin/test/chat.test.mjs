import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

test('演示私信拒绝空白消息，发送后更新预览与顺序，进入会话清除未读', async () => {
  const source = await readFile(new URL('../src/composables/useDemoChats.ts', import.meta.url), 'utf8')
  const code = ts.transpileModule(source.replace("from 'vue'", `from '${import.meta.resolve('vue')}'`),
    { compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.ESNext } }).outputText
  const { useDemoChats } = await import('data:text/javascript;base64,' + Buffer.from(code).toString('base64'))
  const state = useDemoChats()
  const chat = state.chats.value[1]
  const count = chat.messages.length
  assert.equal(state.send(chat.id, '  '), false)
  assert.equal(chat.messages.length, count)
  assert.equal(state.send(chat.id, '  明天图书馆见  '), true)
  assert.equal(state.chats.value[0].id, chat.id)
  assert.equal(chat.messages.at(-1).text, '明天图书馆见')
  state.open(chat.id)
  assert.equal(chat.unread, 0)
  assert.equal(state.send('missing', '你好'), false)
})
