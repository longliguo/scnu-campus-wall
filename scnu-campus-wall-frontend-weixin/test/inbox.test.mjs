import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

async function summary(api) {
  const source = await readFile(new URL('../src/composables/useInboxSummary.ts', import.meta.url), 'utf8')
  globalThis.__inboxTestApi = api
  const code = ts.transpileModule(source
    .replace("from 'vue'", `from '${import.meta.resolve('vue')}'`)
    .replace("import { session } from '../api/client'", "const session = shallowRef('test-token')")
    .replace("import { api } from '../api/community'", 'const api = globalThis.__inboxTestApi')
    .replace("import { chatApi } from '../api/chat'", 'const chatApi = { unreadCount: async () => ({ count: 0 }) }'),
  { compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.ESNext } }).outputText
  const module = await import('data:text/javascript;base64,' + Buffer.from(code).toString('base64'))
  delete globalThis.__inboxTestApi
  return { ...module.useInboxSummary(), push: snapshot => module.applyInboxCounts('test-token', snapshot) }
}

test('推送未读总数独立于第一页预览数量，刷新预览不改变计数', async () => {
  let count = 45
  const state = await summary({
    mine: async () => ({ id: 'user' }),
    notices: async () => ({ items: [{ id: 'preview' }], hasMore: true }),
    unreadCount: async type => ({ count: type === 'comment' ? count : 3 }),
  })
  state.push({like:3,comment:count,chat:0})
  await state.refresh()
  assert.equal(state.unreadComments.value.length, 1)
  assert.equal(state.unreadCommentCount.value, 45)
  assert.equal(state.unreadCount.value, 48)
  count = 1
  state.push({like:3,comment:count,chat:0})
  await state.refresh(true)
  assert.equal(state.unreadCount.value, 4)
})

test('首次失败后重试、刷新均标记已读，下一页不改变已读边界', async () => {
  const source = await readFile(new URL('../src/pages/inbox/index.vue', import.meta.url), 'utf8')
  const start = source.indexOf('async (page, cursor) => {')
  const end = source.indexOf('\n})', start)
  const body = source.slice(start, end + 2)
  let fail = true
  let newest = 'first'
  const marked = []
  let refreshed = 0
  const fetch = new Function('api', 'type', 'refresh', `return (${body})`)(
    {
      notices: async () => {
        if (fail) throw new Error('网络失败')
        return { items: [{ id: newest }], hasMore: true }
      },
      markNoticesRead: async (type, id) => marked.push([type, id]),
    }, { value: 'comment' }, async () => { refreshed++ },
  )
  await assert.rejects(fetch(1), /网络失败/)
  assert.deepEqual(marked, [])
  fail = false
  await fetch(1)
  newest = 'newer'
  await fetch(1)
  await fetch(2, 'cursor')
  assert.deepEqual(marked, [['comment', 'first'], ['comment', 'newer']])
  assert.equal(refreshed, 2)
})
