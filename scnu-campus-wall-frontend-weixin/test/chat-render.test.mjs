import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
import { computed, nextTick, shallowRef, watch, effectScope } from 'vue'

test('聊天首屏等待消息与底部布局就绪，失败后可以重试', async () => {
  const source = await readFile(new URL('../src/pages/chat/index.vue', import.meta.url), 'utf8')
  const script = source.match(/<script setup lang="ts">([^]*?)<\/script>/)[1].replace(/^import .*$/gm, '')
  const code = ts.transpileModule(script + '\nreturn { load, ready, loading, failure }', {}).outputText
  let completeLayout
  let rejectOpen = false
  let readCount = 0
  const state = {
    chats: shallowRef([]), messages: shallowRef({}), userId: shallowRef('me'), revision: shallowRef(0),
    open: async () => {
      if (rejectOpen) throw new Error('加载失败')
      return { chat: { name: '测试会话' }, hasMore: false }
    },
    read: async () => { readCount++ },
  }
  const uni = { setNavigationBarTitle() {}, createSelectorQuery: () => ({
    select() { return this }, boundingClientRect() { return this }, exec(callback) { completeLayout = callback },
  }) }
  const scope = effectScope()
  const noop = () => {}
  const page = scope.run(() => new Function('computed', 'nextTick', 'shallowRef', 'watch', 'onLoad', 'onShow', 'onHide', 'onUnload', 'useChats', 'useMyAvatar', 'requireSession', 'uni', code)(
    computed, nextTick, shallowRef, watch, noop, noop, noop, noop, () => state, () => shallowRef(''), () => true, uni,
  ))
  try {
    assert.equal(page.ready.value, false)
    const pending = page.load()
    for (let i = 0; i < 10; i++) await nextTick()
    assert.equal(page.ready.value, false, '布局确认前不能展示中间位置')
    assert.equal(readCount, 0)
    assert.equal(typeof completeLayout, 'function')
    completeLayout([])
    await pending
    assert.equal(page.ready.value, true)
    assert.equal(page.loading.value, false)
    rejectOpen = true
    await page.load()
    assert.equal(page.ready.value, false)
    assert.equal(page.failure.value, '加载失败')
    rejectOpen = false
    completeLayout = undefined
    const retry = page.load()
    for (let i = 0; i < 10; i++) await nextTick()
    completeLayout([])
    await retry
    assert.equal(page.ready.value, true)
    assert.equal(page.failure.value, '')
  } finally { scope.stop() }
})
