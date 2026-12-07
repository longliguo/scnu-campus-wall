<script setup lang="ts">
import { imageUrl } from '../api/client'
import type { Post } from '../api/types'
import { relativeTime } from '../ui'
import Avatar from './Avatar.vue'
import WallIcon from './WallIcon.vue'
import AuditImage from './AuditImage.vue'

defineProps<{ post: Post; removable?: boolean; removing?: boolean; showAudit?: boolean }>()
defineEmits<{ open: [id: string]; remove: [id: string]; audit: [] }>()
const auditLabels = { WAITING: '待审核', PROCESSING: '审核中', PENDING: '待人工审核', APPROVED: '审核已通过', REJECTED: '审核未通过，查看原因', ERROR: '审核异常，查看原因' }
</script>

<template>
  <view class="post-card" @tap="$emit('open', post.id)">
    <Avatar :name="post.author" :path="post.avatar" />
    <button v-if="showAudit && post.auditStatus" class="audit-status" :aria-label="auditLabels[post.auditStatus]" @tap.stop="$emit('audit')">
      <WallIcon :name="post.auditStatus === 'APPROVED' ? 'audit-approved' : ['WAITING', 'PROCESSING', 'PENDING'].includes(post.auditStatus) ? 'audit-pending' : 'audit-rejected'" />
    </button>
    <view class="post-main">
      <view class="row between">
        <view class="post-byline">
          <view class="author-line"><text class="post-author">{{ post.author }}</text><text v-if="post.authorVerified" class="verified-mark">校园认证</text></view>
          <text class="post-meta">{{ relativeTime(post.createdAt) }} · {{ post.views }}次围观</text>
        </view>
        <button v-if="removable" class="post-remove row" :disabled="removing" @tap.stop="$emit('remove', post.id)">
          <WallIcon name="trash-active" />删除
        </button>
        <text v-else-if="post.pinned" class="post-pin">置顶中</text>
      </view>
      <text class="body-copy post-preview">{{ post.content }}</text>
      <text v-if="post.content.length > 105" class="expand">展开全文</text>
      <view v-if="post.images.length" class="grid" :class="{ multiple: post.images.length > 1 }">
        <template v-if="post.auditStatus && post.auditStatus !== 'APPROVED'">
          <AuditImage v-for="(path, index) in post.images" :key="path + index" :path="path" />
        </template>
        <template v-else>
          <image v-for="(path, index) in post.images" :key="path + index" :src="imageUrl(path)" mode="aspectFill" lazy-load />
        </template>
      </view>
      <view class="row between metadata">
        <text class="wall-tag"># {{ post.categoryLabel }}</text>
        <view class="row counts">
          <view class="row"><WallIcon name="bubble" /><text>{{ post.comments }}</text></view>
          <view class="row"><WallIcon :name="post.liked ? 'like-active' : 'like'" /><text>{{ post.likes }}</text></view>
        </view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.post-card { position: relative; display: flex; align-items: flex-start; gap: 12rpx; background: #fff; border: 1rpx solid var(--wall-border); border-radius: 20rpx; padding: 22rpx; margin-bottom: 16rpx; }
.post-main, .post-byline { min-width: 0; flex: 1; }
.post-author { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #333; font-size: 25rpx; line-height: 1.45; }
.author-line { display: flex; align-items: center; gap: 6rpx; min-width: 0; }
.verified-mark { flex: none; padding: 2rpx 5rpx; border-radius: 4rpx; background: var(--wall-primary); color: #fff; font-size: 16rpx; line-height: 1.25; }
.post-meta { display: block; color: var(--wall-muted); font-size: 22rpx; line-height: 1.5; }
.post-pin { flex: none; color: var(--wall-primary); font-size: 20rpx; padding: 4rpx 10rpx; border-radius: 6rpx; background: var(--wall-soft); }
.post-remove { flex: none; padding: 4rpx 13rpx; border-radius: 5rpx; border: 1rpx solid #f1f1f1; background: #fff; color: #777; font-size: 21rpx; gap: 5rpx; }
.post-remove .wall-icon { width: 21rpx; height: 21rpx; }
.expand { display: block; color: var(--wall-primary); font-size: 24rpx; margin: -10rpx 0 14rpx; }
.post-preview { display: -webkit-box; margin: 15rpx 0 22rpx; color: #1e2430; font-size: 30rpx; line-height: 1.45; -webkit-line-clamp: 4; -webkit-box-orient: vertical; overflow: hidden; }
.grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8rpx; margin-bottom: 16rpx; }
.grid image { width: 100%; height: 145rpx; border-radius: 8rpx; background: #f1f1f1; }
.grid.multiple { width: 80%; }
.grid.multiple image { height: auto; aspect-ratio: 1 / 1; }
.metadata > .wall-tag { min-width: 0; overflow: hidden; text-overflow: ellipsis; }
.counts { flex: none; gap: 24rpx; color: var(--wall-muted); font-size: 25rpx; }
.counts .row { gap: 5rpx; }
.counts .wall-icon { width: 29rpx; height: 29rpx; }
.audit-status { position: absolute; left: 10rpx; bottom: 0; width: 88rpx; height: 88rpx; padding: 0; background: transparent; display: flex; align-items: center; justify-content: center; }
.audit-status .wall-icon { width: 30rpx; height: 30rpx; }
.grid :deep(.audit-image) { width: 100%; height: 145rpx; border-radius: 8rpx; }
.grid.multiple :deep(.audit-image) { height: auto; aspect-ratio: 1 / 1; }
</style>
