<script setup lang="ts">
import { imageUrl } from '../api/client'
import type { Post } from '../api/types'
import { relativeTime } from '../ui'
import Avatar from './Avatar.vue'
import WallIcon from './WallIcon.vue'

defineProps<{ post: Post; removable?: boolean; removing?: boolean }>()
defineEmits<{ open: [id: number]; remove: [id: number] }>()
</script>

<template>
  <view class="post-card" @tap="$emit('open', post.id)">
    <Avatar :name="post.author" :path="post.avatar" />
    <view class="post-main">
      <view class="row between">
        <view class="post-byline">
          <text class="post-author">{{ post.author }}</text>
          <text class="post-meta">{{ relativeTime(post.createdAt) }} · {{ post.views }}次围观</text>
        </view>
        <button v-if="removable" class="post-remove row" :disabled="removing" @tap.stop="$emit('remove', post.id)">
          <WallIcon name="trash-active" />删除
        </button>
        <text v-else-if="post.pinned" class="post-pin">置顶中</text>
      </view>
      <text class="body-copy post-preview">{{ post.content }}</text>
      <text v-if="post.content.length > 105" class="expand">展开全文</text>
      <view v-if="post.images.length" class="grid">
        <image v-for="(path, index) in post.images.slice(0, 3)" :key="path + index" :src="imageUrl(path)" mode="aspectFill" lazy-load />
      </view>
      <view class="row between metadata">
        <text class="wall-tag"># {{ post.categoryLabel }}</text>
        <view class="row counts">
          <text class="row"><WallIcon name="bubble" />{{ post.comments }}</text>
          <text class="row"><WallIcon :name="post.liked ? 'like-active' : 'like'" />{{ post.likes }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.post-card { display: flex; align-items: flex-start; gap: 12rpx; background: #fff; border-radius: 16rpx; padding: 20rpx; margin-bottom: 16rpx; }
.post-main, .post-byline { min-width: 0; flex: 1; }
.post-author { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #333; font-size: 25rpx; line-height: 1.45; }
.post-meta { display: block; color: #888; font-size: 22rpx; line-height: 1.5; }
.post-pin { flex: none; color: #397ccf; font-size: 20rpx; padding: 4rpx 10rpx; border-radius: 6rpx; background: #eaf3ff; }
.post-remove { flex: none; padding: 4rpx 13rpx; border-radius: 5rpx; border: 1rpx solid #f1f1f1; background: #fff; color: #777; font-size: 21rpx; gap: 5rpx; }
.post-remove .wall-icon { width: 21rpx; height: 21rpx; }
.expand { display: block; color: #367dcc; font-size: 24rpx; margin: -10rpx 0 14rpx; }
.post-preview { display: -webkit-box; margin: 15rpx 0 22rpx; color: #1e2430; font-size: 30rpx; line-height: 1.45; -webkit-line-clamp: 4; -webkit-box-orient: vertical; overflow: hidden; }
.grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8rpx; margin-bottom: 16rpx; }
.grid image { width: 100%; height: 145rpx; border-radius: 8rpx; background: #f1f1f1; }
.counts { gap: 24rpx; color: #888; font-size: 25rpx; }
.counts .row { gap: 5rpx; }
.counts .wall-icon { width: 29rpx; height: 29rpx; }
</style>
