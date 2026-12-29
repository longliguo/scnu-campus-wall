<script setup lang="ts">
import type { Notice } from '../api/types'
import { openPost, relativeTime } from '../ui'
import Avatar from './Avatar.vue'
import WallIcon from './WallIcon.vue'

defineProps<{ notice: Notice }>()
defineEmits<{ reply: [notice: Notice] }>()
</script>

<template>
  <view class="sky-card notice-card">
    <view class="row notice-head">
      <Avatar :name="notice.actor" :path="notice.avatar" />
      <view class="actor">
        <view class="actor-line"><text class="actor-name">{{ notice.actor }}</text><view v-if="notice.actorVerified" class="verified-mark row"><WallIcon name="campus/verified" />校园认证</view></view>
        <text class="notice-time">{{ relativeTime(notice.createdAt) }} · {{ notice.type === 'like'
          ? (notice.commentId ? '点赞了你的评论' : '点赞了你的帖子') : '评论或回复了你' }}</text>
      </view>
      <button v-if="notice.type === 'comment' && notice.postAvailable !== false && notice.postId && notice.commentId" class="reply row" @tap="$emit('reply', notice)">
        <view class="reply-label row"><WallIcon name="post/message" />回复</view>
      </button>
    </view>
    <text v-if="notice.type === 'comment'" class="notice-content">{{ notice.content || '[图片]' }}</text>
    <button class="original row" :disabled="notice.postAvailable === false || !notice.postId" @tap="notice.postId && openPost(notice.postId, notice.commentId)">
      <text class="original-tag">{{ notice.type === 'like' && notice.commentId ? '原评论' : '原帖' }}</text>
      <text class="original-preview">{{ notice.type === 'like' && notice.commentId && notice.postAvailable !== false ? notice.content || '[图片]' : notice.postPreview }}</text>
    </button>
  </view>
</template>

<style scoped>
.notice-card { padding: 14px; }
.notice-head { gap: 10px; }
.notice-head :deep(.avatar) { width: 40px; height: 40px; }
.actor { flex: 1; min-width: 0; }
.actor-line { display: flex; align-items: center; gap: 5px; }
.actor-name { min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; font-size: 15px; font-weight: 700; }
.verified-mark { flex: none; gap: 2px; color: var(--wall-primary); font-size: 11px; }
.verified-mark :deep(.wall-icon) { width: 14px; height: 14px; }
.notice-time { display: block; margin-top: 3px; color: var(--wall-muted); font-size: 12px; line-height: 17px; }
.reply { flex: none; min-height: 44px; line-height: 1.35; padding: 0; background: transparent; }
.reply-label { gap: 4px; padding: 7px 11px; font-size: 13px; font-weight: 600; color: var(--wall-primary); background: var(--wall-soft); border-radius: 18px; }
.reply :deep(.wall-icon) { width: 15px; height: 15px; }
.notice-content { display: block; margin-top: 8px; line-height: 1.6; white-space: pre-wrap; overflow-wrap: anywhere; word-break: break-word; }
.original { width: 100%; min-height: 44px; margin-top: 11px; padding: 9px 10px; border-radius: 11px; gap: 8px; text-align: left; line-height: 1.4; background: #f1f7fc; color: #476381; font-size: 13px; }
.original-tag { flex: none; color: #0966b2; background: #daedff; border-radius: 5px; padding: 3px 6px; font-size: 12px; font-weight: 600; }
.original-preview { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.original[disabled] { color: #64758a; background: #f1f4f6; }
.original[disabled] .original-tag { color: #536981; background: #e1e8ed; }
</style>
