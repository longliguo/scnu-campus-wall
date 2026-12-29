<script setup lang="ts">
import type { Comment } from '../../api/types'
import { imageUrl } from '../../api/client'
import { displayTime } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import WallIcon from '../../components/WallIcon.vue'

defineProps<{ comment: Comment; nested?: boolean }>()
defineEmits<{ reply: [comment: Comment]; vote: [comment: Comment] }>()

function preview(path: string) {
  uni.previewImage({ urls: [imageUrl(path)] })
}
</script>

<template>
  <view class="comment-item" :class="{ compact: nested }">
    <Avatar :name="comment.author" :path="comment.avatar" />
    <view class="comment-main">
      <view class="comment-byline row">
        <view class="person row">
          <text class="comment-author">{{ comment.author }}</text>
          <text v-if="comment.postAuthor" class="owner-mark">楼主</text>
          <view v-if="comment.authorVerified" class="verified row"><WallIcon name="campus/verified" />校园认证</view>
        </view>
        <view v-if="nested && comment.replyToAuthor" class="person row">
          <text class="reply-arrow">回复</text>
          <text class="comment-author">{{ comment.replyToAuthor }}</text>
          <text v-if="comment.replyToPostAuthor" class="owner-mark">楼主</text>
          <view v-if="comment.replyToVerified" class="verified row"><WallIcon name="campus/verified" />校园认证</view>
        </view>
      </view>
      <text v-if="comment.content" class="body-copy comment-copy">{{ comment.content }}</text>
      <image v-for="path in comment.images" :key="path" :src="imageUrl(path)" class="comment-image"
        aria-label="查看评论图片" mode="aspectFill" @tap="preview(path)" />
      <view class="row comment-meta">
        <text>{{ displayTime(comment.createdAt) }}</text>
        <button class="reply" @tap="$emit('reply', comment)">回复</button>
        <button class="comment-like row" :class="{ liked: comment.liked }"
          :aria-label="comment.liked ? '取消评论点赞' : '点赞评论'" @tap="$emit('vote', comment)">
          <WallIcon :name="comment.liked ? 'post/liked' : 'like'" /><text v-if="comment.likes">{{ comment.likes }}</text>
        </button>
      </view>
    </view>
  </view>
</template>

<style scoped>
.comment-item { display: flex; align-items: flex-start; gap: 10px; }
.comment-item :deep(.avatar) { width: 34px; height: 34px; }
.comment-main { flex: 1; min-width: 0; }
.comment-byline { flex-wrap: wrap; gap: 3px 5px; line-height: 19px; color: #526e8d; font-size: 13px; }
.person { min-width: 0; max-width: 100%; gap: 4px; }
.comment-author { font-weight: 650; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.owner-mark { flex: none; color: var(--wall-primary); background: #dbeeff; padding: 0 4px; border-radius: 5px; line-height: 17px; font-weight: 600; font-size: 11px; }
.verified { flex: none; gap: 2px; color: var(--wall-primary); font-size: 11px; }
.verified :deep(.wall-icon) { width: 13px; height: 13px; }
.reply-arrow { flex: none; color: var(--wall-muted); }
.comment-copy { display: block; margin-top: 3px; color: #1b3551; font-size: clamp(14px, 3.85vw, 15px); line-height: 1.57; overflow-wrap: anywhere; }
.comment-image { margin-top: 6px; width: 100px; height: 100px; border-radius: 9px; background: #f2f8ff; }
.comment-meta { gap: 8px; min-height: 30px; color: var(--wall-muted); font-size: 11.5px; }
.comment-meta button { flex: none; padding: 0; background: transparent; color: #526e8d; font-size: 12px; min-width: 44px; line-height: 44px; height: 44px; margin: -7px 0; }
.comment-meta .comment-like { margin-left: auto; justify-content: flex-end; gap: 4px; color: var(--wall-muted); }
.comment-like :deep(.wall-icon) { width: 17px; height: 17px; }
.comment-meta .liked { color: var(--wall-primary); }
.compact { gap: 7px; }
.compact :deep(.avatar) { width: 24px; height: 24px; }
.compact .comment-byline { font-size: 12px; }
.compact .comment-copy { font-size: 14px; }
@media (prefers-reduced-motion: no-preference) {
  .comment-like:active, .reply:active { transform: scale(.93); }
  .comment-like, .reply { transition: transform .16s; }
}
</style>
