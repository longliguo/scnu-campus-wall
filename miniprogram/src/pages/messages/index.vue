<script setup lang="ts">
import { shallowRef } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { session, message } from '../../api/client'
import type { Notice } from '../../api/types'
import { useInboxSummary } from '../../composables/useInboxSummary'
import { markNoticesRead, requireSession } from '../../ui'
import BottomNav from '../../components/BottomNav.vue'
import CommentComposer from '../../components/CommentComposer.vue'
import ListState from '../../components/ListState.vue'
import NoticeCard from '../../components/NoticeCard.vue'
import WallIcon from '../../components/WallIcon.vue'
import WallEmpty from '../../components/WallEmpty.vue'

const { user, unreadLikes, unreadComments, refresh } = useInboxSummary()
const loading = shallowRef(false)
const error = shallowRef('')
const reply = shallowRef<Notice>()

async function load() {
  loading.value = true
  error.value = ''
  try { await refresh() }
  catch (cause) { error.value = message(cause) }
  finally { loading.value = false }
}

function openInbox(type: 'like' | 'comment') {
  if (requireSession()) uni.navigateTo({ url: '/pages/inbox/index?type=' + type })
}

async function clearUnread() {
  if (!user.value) return
  await load()
  if (error.value || !user.value) return
  markNoticesRead(user.value, 'like', Date.parse(unreadLikes.value[0]?.createdAt || '') || 0)
  markNoticesRead(user.value, 'comment', Date.parse(unreadComments.value[0]?.createdAt || '') || 0)
  uni.showToast({ title: '已标记为已读', icon: 'none' })
}

onShow(load)
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
</script>

<template>
  <view class="wall-page inbox with-nav">
    <view class="options">
      <button class="notice-option row" @tap="openInbox('like')">
        <WallIcon name="like-alert" />点赞我的<WallIcon class="arrow" name="chevron" />
        <text v-if="unreadLikes.length" class="option-badge">{{ unreadLikes.length }}</text>
      </button>
      <button class="notice-option row" @tap="openInbox('comment')">
        <WallIcon name="comment" />评论我的<WallIcon class="arrow" name="chevron" />
        <text v-if="unreadComments.length" class="option-badge">{{ unreadComments.length }}</text>
      </button>
    </view>
    <view class="inbox-panel">
      <button class="read-all row" :disabled="!user || loading" @tap="clearUnread"><WallIcon name="eraser" />清空所有未读消息</button>
      <view v-if="!session" class="empty-panel">
        <WallEmpty label="登录后可查看收到的互动" />
        <button class="link" @tap="requireSession">选择身份</button>
      </view>
      <ListState v-else-if="error || loading" :loading="loading" :error="error" :empty="false" label="" @retry="load" />
      <view v-else-if="!unreadComments.length" class="empty-panel"><WallEmpty label="您暂时还没有被评论消息~" /></view>
      <view v-else class="unread-list">
        <NoticeCard v-for="notice in unreadComments" :key="notice.id" :notice="notice" @reply="reply = $event" />
      </view>
    </view>
    <CommentComposer v-if="reply?.commentId" :post-id="reply.postId"
      :quote="{ id: reply.commentId, author: reply.actor, content: reply.content }"
      @close="reply = undefined" @sent="reply = undefined" />
  </view>
  <BottomNav active="messages" />
</template>
<style scoped>
.inbox { display: flex; flex-direction: column; min-height: calc(100vh - 44px); background: #f2f3f5; }
.options { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 28rpx; padding: 24rpx 35rpx 28rpx; }
.notice-option { justify-content: center; gap: 12rpx; min-height: 105rpx; padding: 0 8rpx; background: white; border: 1rpx solid #eee; border-radius: 12rpx; color: #424242; font-size: 28rpx; white-space: nowrap; }
.notice-option.chosen { border-color: #e7edf5; }
.notice-option .wall-icon { width: 48rpx; height: 48rpx; }
.notice-option .arrow { width: 19rpx; height: 19rpx; }
.inbox-panel { flex: 1; display: flex; flex-direction: column; min-height: 0; border-radius: 38rpx 38rpx 0 0; background: #fff; }
.read-all { width: 100%; justify-content: center; min-height: 90rpx; padding: 10rpx; background: transparent; color: #777; font-size: 27rpx; }
.read-all[disabled] { background: transparent; color: #999; }
.empty-panel { flex: 1; min-height: 470rpx; padding: 55rpx 20rpx 30rpx; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.notice-option { position: relative; overflow: visible; }
.option-badge { position: absolute; right: -6rpx; top: -11rpx; min-width: 30rpx; padding: 2rpx 5rpx; border-radius: 20rpx; color: #fff; background: #f42e24; font-size: 19rpx; }
.unread-list { padding: 0 14rpx; }
</style>
