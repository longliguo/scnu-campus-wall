<script setup lang="ts">
import type { Post } from '../api/types'
import { imageUrl } from '../api/client'

defineProps<{ posts: Post[] }>()
defineEmits<{ open: [id: string] }>()
</script>

<template>
  <view class="hot-strip">
    <view class="hot-logo"><text>十大</text><text>热榜</text></view>
    <swiper class="ticker" vertical :circular="posts.length > 1" :autoplay="posts.length > 1" :interval="3300">
      <swiper-item v-for="(post, index) in posts" :key="post.id">
        <button class="hot-item row" @tap="$emit('open', post.id)">
          <view class="hot-copy"><text class="hot-rank" :class="'rank-' + (index + 1)">{{ index + 1 }}</text><text>{{ post.content }}</text></view>
          <image v-if="post.images.length" :src="imageUrl(post.images[0])" class="hot-thumb" mode="aspectFill" />
        </button>
      </swiper-item>
    </swiper>
  </view>
</template>

<style scoped>
.hot-strip { width: 100%; display: flex; align-items: center; gap: 20rpx; padding: 22rpx 24rpx; border-radius: 0; background: #fff; text-align: left; }
.hot-logo { flex: none; padding: 6rpx 10rpx; border-radius: 10rpx; background: var(--wall-soft); color: var(--wall-primary); font-size: 25rpx; line-height: 1.22; font-weight: 800; font-style: italic; }
.hot-logo text { display: block; }
.ticker { flex: 1; min-width: 0; height: 79rpx; }
.hot-item { width: 100%; height: 100%; padding: 0; gap: 11rpx; text-align: left; background: #fff; }
.hot-copy { display: -webkit-box; flex: 1; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; font-weight: 700; line-height: 1.55; color: #171717; }
.hot-rank { color: #222; font-size: 20rpx; padding: 2rpx 8rpx 4rpx; border-radius: 3rpx; margin-right: 9rpx; vertical-align: 2rpx; }
.rank-1, .rank-2, .rank-3 { color: #fff; background: #e65951; }
.rank-2 { background: #e98b42; }
.rank-3 { background: #baa275; }
.hot-thumb { width: 98rpx; height: 68rpx; border-radius: 5rpx; }
</style>
