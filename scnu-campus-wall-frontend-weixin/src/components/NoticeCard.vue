<script setup lang="ts">
import type { Notice } from '../api/types'
import { openPost, relativeTime } from '../ui'
import Avatar from './Avatar.vue'
import WallIcon from './WallIcon.vue'

defineProps<{ notice: Notice }>()
defineEmits<{ reply: [notice: Notice] }>()
</script>

<template>
  <view class="notice-card">
    <view class="row notice-head">
      <Avatar :name="notice.actor" :path="notice.avatar" />
      <view class="actor">
        <view class="actor-line"><text class="actor-name">{{ notice.actor }}</text><text v-if="notice.actorVerified" class="verified-mark">校园认证</text></view>
        <text class="notice-time">{{ relativeTime(notice.createdAt) }} · {{ notice.type === 'like'
          ? (notice.commentId ? '点赞了你的评论' : '点赞了你的帖子') : '评论或回复了你' }}</text>
      </view>
      <button v-if="notice.type === 'comment' && notice.postAvailable !== false" class="reply row" @tap="$emit('reply', notice)">
        <WallIcon name="edit" />回复
      </button>
    </view>
    <text v-if="notice.type === 'comment'" class="notice-content">{{ notice.content }}</text>
    <button class="original row" :disabled="notice.postAvailable === false" @tap="notice.postId && openPost(notice.postId, notice.commentId)">
      <text class="original-tag">{{ notice.type === 'like' && notice.commentId ? '原评论' : '原贴' }}</text>
      <text class="original-preview">{{ notice.type === 'like' && notice.commentId && notice.postAvailable !== false ? notice.content : notice.postPreview }}</text>
    </button>
  </view>
</template>

<style scoped>
.notice-card { margin-bottom: 17rpx; padding: 21rpx 23rpx; border-radius: 10rpx; background: #fff; }
.notice-head { gap: 11rpx; }
.notice-head .avatar { width: 59rpx; height: 59rpx; }
.actor { flex: 1; min-width: 0; }
.actor-name, .notice-time { display: block; }
.actor-name { color: #495d83; font-size: 24rpx; }
.actor-line { display: flex; align-items: center; gap: 6rpx; }
.verified-mark { flex: none; padding: 2rpx 5rpx; border-radius: 4rpx; background: var(--wall-primary); color: #fff; font-size: 16rpx; line-height: 1.25; }
.notice-time { color: #777; font-size: 22rpx; }
.reply { gap: 5rpx; border: 1rpx solid #f1f1f1; border-radius: 30rpx; padding: 7rpx 12rpx; color: #333; background: #fff; font-size: 24rpx; }
.reply .wall-icon { width: 22rpx; height: 22rpx; }
.notice-content { display: block; color: #171717; margin-top: 9rpx; white-space: pre-wrap; overflow-wrap: anywhere; }
.original { width: 100%; min-height: 61rpx; margin-top: 15rpx; padding: 8rpx 12rpx; border-radius: 3rpx; gap: 9rpx; text-align: left; background: #f1f1f1; color: #686868; font-size: 25rpx; }
.original-tag { flex: none; color: white; background: var(--wall-primary); padding: 2rpx 7rpx; font-size: 23rpx; }
.original-preview { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
</style>
