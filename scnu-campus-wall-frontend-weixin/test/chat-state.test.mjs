import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
const url = code => 'data:text/javascript;base64,' + Buffer.from(code).toString('base64')
const compile = source => ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.ESNext } }).outputText
test('实时刷新保留下一页，加载期间的事件排队补刷，换身份丢弃旧响应', async () => {
  const vue = import.meta.resolve('vue')
  const client = url(`import {ref} from '${vue}'; export const session=ref('test');`)
  const api = url('export const chatApi={list:(...args)=>globalThis.chatStateFixture.list(...args)};export const chatSocketUrl=()=>"ws://test";')
  const sync = url(compile(await readFile(new URL('../src/api/chat-sync.ts', import.meta.url), 'utf8')))
  let source = await readFile(new URL('../src/composables/useChats.ts', import.meta.url), 'utf8')
  source = source.replace("from 'vue'", `from '${vue}'`).replace("from '../api/client'", `from '${client}'`).replace("from '../api/chat'", `from '${api}'`).replace("from '../api/chat-sync'", `from '${sync}'`).replace("import { applyInboxCounts } from './useInboxSummary'", 'const applyInboxCounts = () => {}')
  const pages = [{items:[{id:'a'}],hasMore:true,nextCursor:'first'}, {items:[{id:'b'}],hasMore:false,nextCursor:null}, {items:[{id:'a',unread:2}],hasMore:true,nextCursor:'first'}]
  globalThis.chatStateFixture = { list: async () => pages.shift() }
  const { useChats } = await import(url(compile(source)))
  const state = useChats()
  await state.refresh(); await state.refresh(true); await state.refresh(false,true)
  assert.deepEqual(state.chats.value.map(row=>row.id),['a','b'])
  assert.equal(state.chats.value[0].unread,2)
  assert.equal(state.hasMore.value,false)
  let release
  globalThis.chatStateFixture.list=()=>new Promise(resolve=>{release=resolve})
  const pending=state.refresh()
  await state.refresh(false,true)
  globalThis.chatStateFixture.list=async()=>({items:[{id:'a',unread:3}],hasMore:false,nextCursor:null})
  release({items:[{id:'a',unread:2}],hasMore:false,nextCursor:null})
  await pending; await new Promise(resolve=>setTimeout(resolve,0))
  assert.equal(state.chats.value[0].unread,3)
  globalThis.chatStateFixture.list=()=>new Promise(resolve=>{release=resolve})
  const old=state.refresh()
  const { session }=await import(client);session.value=''
  await new Promise(resolve=>setTimeout(resolve,0))
  release({items:[{id:'old-user'}],hasMore:false,nextCursor:null})
  await old
  assert.deepEqual(state.chats.value,[])
  delete globalThis.chatStateFixture
})
