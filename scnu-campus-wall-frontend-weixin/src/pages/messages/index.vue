<script setup lang="ts">
import { useChats, chatTime } from '../../composables/useChats'
import { onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'


import { useInboxSummary } from '../../composables/useInboxSummary'
import { requireSession } from '../../ui'
import BottomNav from '../../components/BottomNav.vue'
import Avatar from '../../components/Avatar.vue'
import WallIcon from '../../components/WallIcon.vue'

const { unreadLikeCount, unreadCommentCount, refresh } = useInboxSummary()
const { chats, connect, refresh: refreshChats, loading, error, hasMore } = useChats()
async function load() { if (!requireSession()) return; connect(); await Promise.allSettled([refresh(), refreshChats()]) }
function openChat(id: string) { uni.navigateTo({ url: '/pages/chat/index?id=' + id }) }

function openInbox(type: 'like' | 'comment') {
  if (requireSession()) uni.navigateTo({ url: '/pages/inbox/index?type=' + type })
}

onShow(load)
onReachBottom(() => { if (hasMore.value) void refreshChats(true).catch(() => {}) })
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
</script>

<template>
  <view class="wall-page inbox with-nav">
    <view class="options">
      <button class="notice-option row" @tap="openInbox('like')">
        <WallIcon name="like-alert" />点赞我的<WallIcon class="arrow" name="chevron" />
        <text v-if="unreadLikeCount" class="option-badge">{{ Math.min(99, unreadLikeCount) }}</text>
      </button>
      <button class="notice-option row" @tap="openInbox('comment')">
        <WallIcon name="comment" />评论我的<WallIcon class="arrow" name="chevron" />
        <text v-if="unreadCommentCount" class="option-badge">{{ Math.min(99, unreadCommentCount) }}</text>
      </button>
    </view>
    <view class="inbox-panel">
      <button v-for="chat in chats" :key="chat.id" class="conversation" @tap="openChat(chat.id)">
        <Avatar :name="chat.name" />
        <view class="conversation-body">
          <view class="conversation-top"><text class="chat-name">{{ chat.name }}</text><text class="chat-time">{{ chatTime(chat.latest?.createdAt) }}</text></view>
          <view class="conversation-bottom"><text class="chat-preview">{{ chat.latest?.content || '开始聊天吧' }}</text><text v-if="chat.unread" class="chat-badge">{{ Math.min(99, chat.unread) }}</text></view>
        </view>
      </button>
      <text v-if="loading" class="list-status">加载中…</text>
      <button v-else-if="error" @tap="load">{{ error }}，点击重试</button>
      <text v-else-if="!chats.length" class="list-status">暂无聊天，可从帖子详情发起私信</text>
    </view>
  </view>
  <BottomNav active="messages" />
</template>
<style scoped>
.list-status { padding:40rpx; text-align:center; color:var(--wall-muted); }
.inbox { display: flex; flex-direction: column; min-height: calc(100vh - 44px); background: var(--wall-background); }
.options { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:28rpx; padding:24rpx 35rpx 28rpx; background:url('/static/wall/campus-gym.svg') right bottom / 350rpx auto no-repeat, linear-gradient(135deg,#f5f7fa,#eaf3fa); }
.notice-option { justify-content: center; gap: 12rpx; min-height: 105rpx; padding: 0 8rpx; background: white; border: 1rpx solid #eee; border-radius: 12rpx; color: #424242; font-size: 28rpx; white-space: nowrap; }
.notice-option .wall-icon { width: 48rpx; height: 48rpx; }
.notice-option .arrow { width: 19rpx; height: 19rpx; }
.inbox-panel { flex: 1; display: flex; flex-direction: column; min-height: 0; padding: 8rpx 14rpx; border-radius: 10rpx 10rpx 0 0; background: #fff; }
.notice-option { position: relative; overflow: visible; }
.option-badge { position: absolute; right: -6rpx; top: -11rpx; min-width: 30rpx; padding: 2rpx 5rpx; border-radius: 20rpx; color: #fff; background: #f42e24; font-size: 19rpx; }

.conversation { position:relative; display:flex; align-items:center; gap:14rpx; width:100%; padding:18rpx 23rpx; border-radius:0; background:#fff; text-align:left; line-height:1.4; }
.conversation:not(:last-child)::before { content:''; position:absolute; left:105rpx; right:23rpx; bottom:0; height:1px; background:var(--wall-border); }
.conversation:active { background:var(--wall-soft); }
.conversation-body { flex:1; min-width:0; }
.conversation-bottom { margin-top:6rpx; }
.chat-name { min-width:0; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; color:#333; font-size:25rpx; font-weight:500; line-height:1.45; }

.chat-preview { flex:1; min-width:0; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; color:var(--wall-muted); font-size:25rpx; }
.chat-badge { box-sizing:border-box; flex:none; display:flex; align-items:center; justify-content:center; min-width:28rpx; height:28rpx; padding:0 6rpx; border-radius:20rpx; background:#f42e24; color:#fff; font-size:17rpx; line-height:1; text-align:center; }
.conversation-top, .conversation-bottom { display:flex; align-items:center; justify-content:space-between; gap:18rpx; }
.chat-time { flex:none; font-size:22rpx; color:#777; }
</style>
