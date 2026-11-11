<script setup lang="ts">
import { shallowRef } from 'vue'
import { onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import type { Category, Post } from '../../api/types'
import { usePagedList } from '../../composables/usePagedList'
import { openPost } from '../../ui'
import BottomNav from '../../components/BottomNav.vue'
import ListState from '../../components/ListState.vue'
import PostCard from '../../components/PostCard.vue'
import HotStrip from '../../components/HotStrip.vue'
import WallEmpty from '../../components/WallEmpty.vue'
import WallIcon from '../../components/WallIcon.vue'

const storageKey = 'campus-wall-category'
const category = shallowRef(String(uni.getStorageSync(storageKey) || ''))
const categories = shallowRef<Category[]>([])
const hot = shallowRef<Post[]>([])
let statusBar = 0
// #ifdef MP-WEIXIN
statusBar = uni.getWindowInfo().statusBarHeight || 0
// #endif
const { items, error, loading, hasMore, load, clear } = usePagedList(page => api.posts(page, category.value))

async function refresh() {
  category.value = String(uni.getStorageSync(storageKey) || '')
  await Promise.all([load(), api.categories().then(result => { categories.value = result }).catch(showError),
    api.hot().then(result => { hot.value = result.items }).catch(() => { hot.value = [] })])
}

function filter(code: string) {
  if (category.value === code) return
  category.value = code
  uni.setStorageSync(storageKey, code)
  clear()
  void load()
}

function go(path: string) { uni.reLaunch({ url: '/pages/' + path + '/index' }) }
onShow(refresh)
onPullDownRefresh(async () => { await refresh(); uni.stopPullDownRefresh() })
onReachBottom(() => { void load(false) })
</script>

<template>
  <view class="wall-page campus with-nav">
    <view class="campus-header" :style="{ paddingTop: statusBar + 'px' }">
      <view class="row heading" :class="{ 'native-capsule': statusBar > 0 }">
        <text class="brand">南海华师校园墙</text>
        <button class="search row" @tap="go('discover')"><WallIcon name="search" /><text>搜索帖子</text></button>
      </view>
    </view>
    <HotStrip v-if="hot.length" :posts="hot" @open="openPost" />
    <scroll-view scroll-x class="filters">
      <view class="filter-items">
        <button class="filter" :class="{ current: !category }" @tap="filter('')">全部</button>
        <button v-for="item in categories" :key="item.code" class="filter"
          :class="{ current: category === item.code }" @tap="filter(item.code)">{{ item.label }}</button>
        <button class="filter" :class="{ current: category === 'feature' }" @tap="filter('feature')">校花校草</button>
      </view>
    </scroll-view>
    <view class="feed">
      <PostCard v-for="post in items" :key="post.id" :post="post" @open="openPost" />
      <ListState v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="load()" />
      <view v-else-if="!items.length" class="feed-empty"><WallEmpty label="这个分区还没有帖子" /></view>
      <button v-if="hasMore && !error" class="link wide" :disabled="loading" @tap="load(false)">加载更多</button>
      <text v-else-if="items.length && !loading && !error" class="feed-end">我已经到底啦 (&gt;_&lt;)</text>
    </view>
  </view>
  <BottomNav active="campus" />
</template>

<style scoped>
.campus { min-height: 100vh; background: #f3f3f3; }
.campus-header { background: #f2f2f2; }
.heading { height: 94rpx; gap: 24rpx; padding: 0 28rpx; }
.heading.native-capsule { padding-right: 174rpx; gap: 14rpx; }
.brand { flex: none; color: #101010; font-size: 31rpx; font-weight: 800; letter-spacing: -.4rpx; white-space: nowrap; }
.search { flex: 0 1 194rpx; justify-content: flex-start; gap: 9rpx; min-width: 0; height: 52rpx; padding: 0 14rpx; border-radius: 28rpx; background: #ebebeb; color: #777; font-size: 23rpx; white-space: nowrap; }
.search .wall-icon { width: 26rpx; height: 26rpx; }
.filters { width: 100%; background: #f8f8f8; border-top: 1rpx solid #f1f1f1; white-space: nowrap; }
/* #ifdef H5 */
.filters :deep(.uni-scroll-view) { scrollbar-width: none; }
/* #endif */
.filter-items { display: inline-flex; align-items: stretch; padding: 0 10rpx; }
.filter { flex: none; min-height: 80rpx; display: flex; align-items: center; justify-content: center; padding: 0 18rpx; background: transparent; color: #757575; font-size: 26rpx; border-radius: 0; }
.filter.current { color: #171717; font-weight: 750; }
.feed { padding: 14rpx 22rpx 0; }
.feed-empty { min-height: 420rpx; display: flex; align-items: center; justify-content: center; }
.feed-end { display: block; color: #888; text-align: center; padding: 27rpx; font-size: 24rpx; }
</style>
