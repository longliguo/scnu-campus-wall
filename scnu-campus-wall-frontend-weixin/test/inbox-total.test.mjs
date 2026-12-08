import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

test('后端快照直接更新总数，HTTP预览不覆盖推送，换身份隔离旧数据', async () => {
 const source = (await readFile(new URL('../src/composables/useInboxSummary.ts', import.meta.url), 'utf8'))
  .replace("from 'vue'", `from '${import.meta.resolve('vue')}'`)
  .replace("import { session } from '../api/client'", "export const session = shallowRef('count-test')")
  .replace("import { api } from '../api/community'", 'const api = {mine:async()=>({id:"me"}),notices:async()=>({items:[]}),unreadCount:async()=>{throw Error("不得HTTP查询计数")}}')
  .replace("import { chatApi } from '../api/chat'", 'const chatApi = {unreadCount:async()=>{throw Error("不得HTTP查询计数")}}')
 const code = ts.transpileModule(source, {compilerOptions:{target:ts.ScriptTarget.ES2020,module:ts.ModuleKind.ESNext}}).outputText
 const { useInboxSummary, applyInboxCounts, session } = await import('data:text/javascript;base64,' + Buffer.from(code).toString('base64'))
 const state = useInboxSummary()
 applyInboxCounts('count-test', {like:2,comment:2,chat:120})
 assert.equal(state.unreadCount.value,124)
 await state.refresh()
 assert.equal(state.unreadCount.value,124)
 applyInboxCounts('count-test', {like:0,comment:0,chat:0})
 assert.equal(state.unreadCount.value,0)
 session.value='other'
 applyInboxCounts('count-test', {like:2,comment:2,chat:120})
 assert.equal(state.unreadCount.value,0)
 applyInboxCounts('other', {like:1,comment:0,chat:1})
 assert.equal(state.unreadCount.value,2)
 session.value=''
 assert.equal(state.unreadCount.value,0)
})
