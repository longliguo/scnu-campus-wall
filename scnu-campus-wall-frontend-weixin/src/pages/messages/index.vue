<script setup lang="ts">
import { ref, watch } from 'vue'
import { useChats, chatTime } from '../../composables/useChats'
import { onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { useInboxSummary } from '../../composables/useInboxSummary'
import { session } from '../../api/client'
import { assistantHistory } from '../../api/assistant'
import { requireSession } from '../../ui'
import SkyPage from '../../components/SkyPage.vue'
import BottomNav from '../../components/BottomNav.vue'
import Avatar from '../../components/Avatar.vue'
import AssistantAvatar from '../../components/AssistantAvatar.vue'
import WallIcon from '../../components/WallIcon.vue'

const initial = { text: '点这里，向我提问吧', time: '' }
const preview = ref(initial)
watch(session, () => { preview.value = initial })
async function loadPreview() {
  const owner = session.value
  const data = await assistantHistory(true)
  if (owner !== session.value) return
  const last = data.turns[data.turns.length - 1]
  preview.value = last ? { text: last.answer, time: chatTime(new Date(last.time).toISOString()) } : { text: data.welcome, time: '' }
}
function openAssistant() { if (requireSession()) uni.navigateTo({ url: '/pages/assistant/index' }) }
const { unreadLikeCount, unreadCommentCount, refresh } = useInboxSummary()
const { chats, connect, refresh: refreshChats, loading, error, hasMore } = useChats()
async function load() { if (!requireSession()) return; connect(); await Promise.allSettled([refresh(), refreshChats(), loadPreview()]) }
function openChat(id: string) { uni.navigateTo({ url: '/pages/chat/index?id=' + id }) }

function openInbox(type: 'like' | 'comment') {
  if (requireSession()) uni.navigateTo({ url: '/pages/inbox/index?type=' + type })
}

function loadMore() { if (hasMore.value && !loading.value) void refreshChats(true).catch(() => {}) }

onShow(load)
onReachBottom(loadMore)
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
</script>

<template>
  <SkyPage title="消息中心" home="messages">
    <view class="sky-content inbox">
      <view class="options">
        <button class="notice-option row" @tap="openInbox('like')">
          <view class="option-icon"><WallIcon name="like-alert" /></view>点赞我的
          <text v-if="unreadLikeCount" class="option-badge">{{ Math.min(99, unreadLikeCount) }}</text>
          <WallIcon v-else class="arrow" name="chevron" />
        </button>
        <button class="notice-option row" @tap="openInbox('comment')">
          <view class="option-icon"><WallIcon name="comment" /></view>评论我的
          <text v-if="unreadCommentCount" class="option-badge">{{ Math.min(99, unreadCommentCount) }}</text>
          <WallIcon v-else class="arrow" name="chevron" />
        </button>
      </view>
      <view class="sky-card inbox-panel">
        <button class="assistant-pin" @tap="openAssistant">
          <AssistantAvatar />
          <view class="conversation-body">
            <view class="conversation-top">
              <text class="chat-name">校园墙助手</text><text class="ai-tag">AI</text>
              <text class="chat-time">{{ preview.time }}</text>
            </view>
            <view class="conversation-bottom"><view class="chat-preview">{{ preview.text }}</view></view>
          </view>
        </button>
        <button v-for="chat in chats" :key="chat.id" class="conversation" @tap="openChat(chat.id)">
          <Avatar :name="chat.name" :path="chat.avatar" />
          <view class="conversation-body">
            <view class="conversation-top"><text class="chat-name">{{ chat.name }}</text><text class="chat-time">{{ chatTime(chat.latest?.createdAt) }}</text></view>
            <view class="conversation-bottom"><view class="chat-preview">{{ chat.latest?.content || '开始聊天吧' }}</view><text v-if="chat.unread" class="chat-badge">{{ Math.min(99, chat.unread) }}</text></view>
          </view>
        </button>
        <text v-if="loading" class="list-status" role="status">加载中…</text>
        <button v-else-if="error" class="list-status retry" @tap="load">{{ error }}，点击重试</button>
        <text v-else-if="!chats.length" class="list-status">{{ session ? '暂无其他私信' : '登录后查看互动和私信' }}</text>
        <button v-else-if="hasMore" class="list-status retry" @tap="loadMore">加载更多</button>
      </view>
    </view>
  </SkyPage>
  <BottomNav active="messages" />
</template>

<style scoped>
.options { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 11px; margin-bottom: 13px; }
.notice-option { min-width: 0; min-height: 76px; padding: 0 13px; gap: 9px; line-height: 1.4; border: 1px solid #fff; border-radius: 17px; background: linear-gradient(120deg,#fff 36%,#fff1ef); box-shadow: 0 2px 7px #245d9514, 0 0 0 1px #d6e8f9; color: #1d3049; font-size: 15px; font-weight: 700; white-space: nowrap; }
.notice-option + .notice-option { background: linear-gradient(120deg,#fff 35%,#e2f4ff); }
.option-icon { flex: none; display: grid; place-items: center; width: 38px; height: 38px; border-radius: 13px; background: linear-gradient(145deg,#ff9983,#ef4767); box-shadow: 0 3px 6px #fa6d7038; transform: rotate(-7deg); }
.notice-option + .notice-option .option-icon { background: linear-gradient(140deg,#60cffd,#1276e9); box-shadow: 0 3px 6px #358bd538; transform: rotate(6deg); }
.option-icon :deep(.wall-icon) { width: 23px; height: 23px; filter: brightness(0) invert(1); }
.notice-option :deep(.arrow) { width: 13px; height: 13px; margin-left: auto; }
.option-badge, .chat-badge { box-sizing: border-box; flex: none; min-width: 19px; height: 19px; line-height: 19px; padding: 0 5px; border-radius: 11px; color: #fff; background: #e83453; font-size: 11px; font-weight: 650; text-align: center; }
.option-badge { margin-left: auto; }
.inbox-panel { padding: 0; overflow: hidden; }
.assistant-pin, .conversation { position: relative; display: flex; align-items: center; gap: 12px; width: 100%; height: 77px; padding: 0 15px; border-radius: 0; background: transparent; text-align: left; }
.assistant-pin { background: linear-gradient(115deg,#e4f5ff,#f6fbff 75%); }
.conversation:not(:last-child)::before { content: ''; position: absolute; left: 71px; right: 15px; bottom: 0; height: 1px; background: var(--wall-border); }
.inbox-panel :deep(.avatar), .inbox-panel :deep(.assistant-icon) { width: 44px; height: 44px; box-shadow: 0 0 0 2px #fff, 0 2px 5px #1f68a51a; }
.conversation-body, .chat-preview { flex: 1; min-width: 0; }
.conversation-top, .conversation-bottom { display: flex; align-items: center; gap: 8px; }
.conversation-bottom { margin-top: 5px; }
.chat-name, .chat-preview { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.chat-name { min-width: 0; font-size: 16px; line-height: 22px; color: #172f4c; font-weight: 650; }
.ai-tag { padding: 1px 5px; border-radius: 5px; font-size: 11px; font-weight: 700; color: #0866b5; background: #d5edff; }
.chat-preview { font-size: 14px; line-height: 20px; color: var(--wall-muted); }
.chat-time { flex: none; margin-left: auto; color: var(--wall-muted); font-size: 12px; }
.list-status { display: block; text-align: center; padding: 21px 12px; font-size: 13px; color: var(--wall-muted); }
.retry { background: transparent; color: var(--wall-primary); }
@media (max-width: 369px) {
  .options { gap: 8px; }
  .notice-option { padding: 0 8px; gap: 6px; font-size: 14px; min-height: 66px; }
  .option-icon { width: 32px; height: 32px; border-radius: 11px; }
}
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .option-icon { transition: transform .2s; }
  .notice-option:hover .option-icon { transform: translateY(-3px) rotate(0); }
  .conversation:hover, .assistant-pin:hover { background: #eef8ff; }
}
</style>
