<script setup lang="ts">
import type { Post } from '../api/types'
import { imageUrl } from '../api/client'
import WallIcon from './WallIcon.vue'

defineProps<{ posts: Post[] }>()
defineEmits<{ open: [id: string] }>()

function excerpt(content: string) {
  return content.trim().replace(/\s+/g, ' ')
}
</script>

<template>
  <view class="hot-strip">
    <view class="hot-logo row"><WallIcon name="campus/hot" /><text>十大热榜</text></view>
    <swiper class="ticker" vertical :circular="posts.length > 1" :autoplay="posts.length > 1" :interval="3300">
      <swiper-item v-for="(post, index) in posts" :key="post.id">
        <button class="hot-item row" @tap="$emit('open', post.id)">
          <text class="hot-rank" :class="'rank-' + (index + 1)">{{ index + 1 }}</text>
          <text class="hot-copy">{{ excerpt(post.content) }}</text>
          <image v-if="post.images.length" :src="imageUrl(post.images[0])" class="hot-thumb" mode="aspectFill" aria-hidden="true" />
        </button>
      </swiper-item>
    </swiper>
  </view>
</template>

<style scoped>
.hot-strip { display: flex; align-items: center; margin: 5px 12px 0; padding: 0 8px 0 10px; border-radius: 13px; background: #fff; }
.hot-logo { flex: none; gap: 3px; padding-right: 9px; border-right: 1px solid var(--wall-border); color: #bd5016; font-size: 13px; font-weight: 700; }
.hot-logo :deep(.wall-icon) { width: 18px; height: 18px; }
.ticker { flex: 1; min-width: 0; height: 41px; }
.hot-item { width: 100%; height: 100%; padding: 0 0 0 9px; gap: 8px; text-align: left; background: transparent; font-size: 13px; }
.hot-copy { flex: 1; min-width: 0; color: #1d3049; line-height: 1.5; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.hot-rank { flex: none; font-size: 16px; font-style: italic; font-weight: 900; color: var(--wall-muted); }
.rank-1 { color: #e75a31; }
.rank-2 { color: #b35314; }
.rank-3 { color: #94600b; }
.hot-thumb { flex: none; width: 39px; height: 27px; border-radius: 6px; }
</style>
