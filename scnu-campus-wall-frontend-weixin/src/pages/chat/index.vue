<script setup lang="ts">
import { computed, nextTick, shallowRef, watch } from 'vue'
import { onLoad, onShow, onHide, onUnload } from '@dcloudio/uni-app'
import { useChats, chatTime, messageId } from '../../composables/useChats'
import { showError } from '../../api/client'
import { requireSession } from '../../ui'
import { compareSeq } from '../../api/chat-sync'
import SkyPage from '../../components/SkyPage.vue'
import { useMyAvatar } from '../../composables/useMyAvatar'
import WallEmpty from '../../components/WallEmpty.vue'
import ListState from '../../components/ListState.vue'
import Avatar from '../../components/Avatar.vue'
const myAvatar = useMyAvatar()
const state = useChats()
const { chats, messages, userId } = state
const id = shallowRef(''), draft = shallowRef(''), bottom = shallowRef('')
const loading = shallowRef(false), failure = shallowRef(''), sending = shallowRef(false)
const ready = shallowRef(false)
const historyCursor = shallowRef<string>(), hasOlder = shallowRef(false)
const visible = shallowRef(false), atBottom = shallowRef(true)
const retry = shallowRef<{ id: string; text: string }>()
const chat = computed(() => chats.value.find(item => item.id === id.value))
const rows = computed(() => messages.value[id.value] || [])
function showMessageTime(current: string, previous?: string) {
  return !previous || new Date(current).getTime() - new Date(previous).getTime() >= 5 * 60 * 1000
}
onLoad(options => { id.value = options?.id || ''; void load() })
onShow(() => { visible.value = true; state.connect(); if (id.value) void state.sync(id.value).then(markRead).catch(showError) })
onHide(() => { visible.value = false })
onUnload(() => { visible.value = false })
async function load() {
  if (!requireSession()) return
  loading.value = true; failure.value = ''; ready.value = false
  try {
    const result = await state.open(id.value)
    historyCursor.value = result.cursor; hasOlder.value = result.hasMore
    await scrollToBottom()
    // nextTick 只提交视图更新；等渲染层完成底部布局后再展示首屏。
    await nextTick()
    await new Promise<void>(resolve => {
      uni.createSelectorQuery().select('#message-bottom').boundingClientRect().exec(() => resolve())
    })
    ready.value = true
  } catch (error) { failure.value = error instanceof Error ? error.message : '聊天加载失败' }
  finally { loading.value = false }
  if (!failure.value) await markRead()
}
async function markRead() {
  if (!ready.value || !visible.value || !atBottom.value || loading.value) return
  await nextTick()
  const last = rows.value[rows.value.length - 1]
  if (last) await state.read(id.value, last.seq)
}
async function scrollToBottom() {
  bottom.value = ''; await nextTick(); bottom.value = 'message-bottom'; atBottom.value = true
  await markRead()
}
watch(() => [rows.value.length, state.revision.value], () => { if (visible.value && atBottom.value && !loading.value) void scrollToBottom().catch(showError) })
async function older() {
  if (!hasOlder.value || loading.value || !historyCursor.value) return
  const anchor = rows.value[0]?.id; loading.value = true; atBottom.value = false
  try {
    const page = await state.older(id.value, historyCursor.value)
    hasOlder.value = page.hasMore; historyCursor.value = page.nextCursor || undefined
    await nextTick(); bottom.value = anchor ? 'message-' + anchor : ''
  } catch (error) { showError(error) } finally { loading.value = false }
}
async function submit() {
  if (sending.value || !draft.value.trim()) return
  const text = draft.value.trim()
  if (!retry.value || retry.value.text !== text) retry.value = { id: messageId(), text }
  sending.value = true
  try { await state.send(id.value, retry.value.id, text); draft.value = ''; retry.value = undefined; await scrollToBottom() }
  catch (error) { showError(error) } finally { sending.value = false }
}
function scrolled(event: { detail: { scrollHeight: number; scrollTop: number } }) {
  // 离开底部即停止自动已读；scrolltolower 在确实到达底部后恢复。
  if (event.detail.scrollTop > 0) atBottom.value = false
}
function reachedBottom() { atBottom.value = true; void markRead().catch(showError) }
</script>

<template>
  <SkyPage :title="chat?.name || '私信'" dialogue>
    <view v-if="!failure" class="chat-page">
      <text v-if="!ready" class="initial-loading">加载中…</text>
      <scroll-view class="message-scroll" :class="{ 'initial-layout': !ready }" @scroll="scrolled" @scrolltolower="reachedBottom" @scrolltoupper="older" scroll-y :scroll-into-view="bottom">
        <view class="message-list">
          <button v-if="hasOlder" class="older" :disabled="loading" @tap="older">{{ loading ? '加载中…' : '加载更早消息' }}</button>
          <view v-if="ready && !rows.length" class="sky-end"><WallEmpty scene="mine" label="还没有消息，打个招呼吧" /></view>
          <view v-for="(item, index) in rows" :id="'message-' + item.id" :key="item.id">
            <text v-if="showMessageTime(item.createdAt, rows[index - 1]?.createdAt)" class="message-time">{{ chatTime(item.createdAt) }}</text>
            <view class="message-row" :class="{ mine: item.senderId === userId }">
              <Avatar class="chat-avatar" :name="item.senderId === userId ? '我' : chat?.name || ''" :path="item.senderId === userId ? myAvatar : chat?.avatar" />
              <text class="bubble">{{ item.content }}</text>
              <text v-if="item.senderId === userId && chat" class="read-status">{{ compareSeq(chat.peerReadSeq, item.seq) >= 0 ? '已读' : '未读' }}</text>
            </view>
          </view>
          <view id="message-bottom" class="message-bottom" />
        </view>
      </scroll-view>
      <view class="composer">
        <input v-model="draft" class="message-input" :disabled="!ready" placeholder="发消息，聊一聊吧…" :maxlength="500" confirm-type="send" aria-label="私信内容" @confirm="submit" @focus="scrollToBottom" />
        <button class="send-button" :disabled="!ready || sending || !draft.trim()" @tap="submit">{{ sending ? '发送中' : retry ? '重试' : '发送' }}</button>
      </view>
    </view>
    <view v-else class="missing" role="alert"><ListState :loading="loading" :error="failure" empty label="会话不存在" @retry="load" /></view>
  </SkyPage>
</template>

<style scoped src="../dialogue.css"></style>
<style scoped>
.read-status { align-self: flex-end; flex: none; color: #4a6680; font-size: 12px; }
.initial-layout { visibility: hidden; }
.initial-loading { position: absolute; top: 30px; left: 0; right: 0; text-align: center; color: var(--wall-muted); }
.older { padding: 12px; color: var(--wall-primary); font-size: 13px; background: transparent; }
.message-bottom { height: 6px; }
.missing { margin: 9px 12px; }
.message-list .sky-end { padding-top: 12vh; }
</style>
