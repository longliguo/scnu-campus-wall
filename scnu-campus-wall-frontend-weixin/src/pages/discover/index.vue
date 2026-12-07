<script setup lang="ts">
import { shallowRef } from 'vue'
import { onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { message } from '../../api/client'
import type { Post } from '../../api/types'
import { usePagedList } from '../../composables/usePagedList'
import { usePostSync } from '../../composables/usePostSync'
import { openPost } from '../../ui'
import BottomNav from '../../components/BottomNav.vue'
import ListState from '../../components/ListState.vue'
import PostCard from '../../components/PostCard.vue'
import WallEmpty from '../../components/WallEmpty.vue'
import WallIcon from '../../components/WallIcon.vue'

const key = 'campus-wall-search'
const stored = uni.getStorageSync(key)
const history = shallowRef<string[]>(Array.isArray(stored) ? stored : [])
const query = shallowRef('')
const active = shallowRef('')
const hot = shallowRef<Post[]>([])
const hotError = shallowRef('')
const hotLoading = shallowRef(false)
const { items, loading, error, hasMore, clear, load, retry } = usePagedList((page, cursor) => api.posts(page, '', active.value, cursor))
usePostSync(items)

async function loadHot() {
  hotLoading.value = true
  hotError.value = ''
  try { hot.value = (await api.hot()).items }
  catch (cause) { hotError.value = message(cause) }
  finally { hotLoading.value = false }
}

function search(value = query.value) {
  const keyword = value.trim()
  if (keyword.length > 60) {
    uni.showToast({ title: '搜索条件最多 60 个字符', icon: 'none' })
    return
  }
  if (keyword && Array.from(keyword).length < 2) {
    uni.showToast({ title: '请输入至少 2 个字符', icon: 'none' })
    return
  }
  active.value = query.value = keyword
  clear()
  if (!active.value) return
  history.value = [active.value, ...history.value.filter(item => item !== active.value)].slice(0, 12)
  uni.setStorageSync(key, history.value)
  void load()
}

function clearHistory() {
  history.value = []
  uni.removeStorageSync(key)
}

function removeHistory(word: string) {
  history.value = history.value.filter(item => item !== word)
  if (history.value.length) uni.setStorageSync(key, history.value)
  else uni.removeStorageSync(key)
}

onShow(loadHot)
onPullDownRefresh(async () => { await (active.value ? load() : loadHot()); uni.stopPullDownRefresh() })
onReachBottom(() => { if (active.value) void load(false) })
</script>

<template>
  <view class="wall-page discover with-nav">
    <view class="search-panel">
      <view class="search-field row">
        <button class="search-action" aria-label="搜索" @tap="search()"><WallIcon name="search" /></button>
        <input v-model="query" class="search-input" confirm-type="search" maxlength="60" placeholder="搜索帖子和文章" @confirm="search()" />
        <button v-if="query" class="reset-search" aria-label="清除关键词" @tap="search('')">⊗</button>
      </view>
      <view class="history">
        <view class="row history-heading">
          <text class="section-title">搜索历史</text>
          <button class="clear row" :disabled="!history.length" @tap="clearHistory"><WallIcon name="trash" />清空</button>
        </view>
        <view v-if="history.length" class="row wrap">
          <view v-for="word in history" :key="word" class="word row">
            <button @tap="search(word)">{{ word }}</button>
            <button class="remove-word" :aria-label="'删除搜索记录 ' + word" @tap="removeHistory(word)">×</button>
          </view>
        </view>
        <text v-else class="history-empty">暂无搜索记录~</text>
      </view>
    </view>
    <view v-if="active" class="result">
      <PostCard v-for="post in items" :key="post.id" :post="post" @open="openPost" />
      <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
      <view v-else-if="!items.length" class="discover-empty"><WallEmpty label="没找到相关帖子" /></view>
      <button v-if="hasMore && !loading && !error" class="link wide" :disabled="loading" @tap="load(false)">加载更多</button>
    </view>
    <view v-else class="hot-list">
      <view class="row hot-heading"><WallIcon name="flame" /><text class="section-title">热门帖子</text><text class="caption">大家都在看</text></view>
      <button v-for="(post, index) in hot" :key="post.id" class="rank-row row" @tap="openPost(post.id)">
        <text class="rank" :class="'rank-' + (index + 1)">{{ index + 1 }}</text>
        <text class="excerpt">{{ post.content }}</text><text class="views">{{ post.views }} 热度</text>
      </button>
      <ListState :loading="hotLoading" :error="hotError" :empty="!hot.length" label="暂无热门帖子" @retry="loadHot" />
    </view>
  </view>
  <BottomNav active="discover" />
</template>

<style scoped>
.discover { min-height: calc(100vh - 44px); display: flex; flex-direction: column; background: #fff; }
.search-panel { padding: 20rpx 32rpx 16rpx; background: url("/static/wall/campus-teaching.svg") right bottom / 350rpx auto no-repeat, linear-gradient(135deg, #fff, var(--wall-soft)); }
.search-field { height: 68rpx; background: var(--wall-soft); gap: 0; border-radius: 16rpx; }
.search-input { flex: 1; min-width: 0; padding-right: 16rpx; font-size: 29rpx; }
.search-action { background: transparent; display: flex; justify-content: center; align-items: center; width: 70rpx; min-height: 68rpx; padding: 0; }
.search-action .wall-icon { width: 36rpx; height: 36rpx; }
.history { padding-top: 10rpx; }
.section-title { color: var(--wall-heading); font-size: 30rpx; font-weight: 750; }
.history-heading { justify-content: space-between; min-height: 44rpx; }
.history .clear { display: flex; flex: none; margin: 0 0 0 auto; background: transparent; color: #777; min-height: 42rpx; padding: 0; gap: 5rpx; font-size: 30rpx; }
.history .clear[disabled] { background: transparent; color: #999; }
.clear .wall-icon { width: 30rpx; height: 30rpx; }
.history-empty { display: block; padding: 14rpx 0 12rpx; text-align: center; color: #777; font-size: 23rpx; }
.word { min-height: 52rpx; max-width: 100%; gap: 2rpx; padding: 0 8rpx; background: #f1f1f1; border-radius: 6rpx; color: #333; }
.word button, .word uni-button { min-width: 0; padding: 9rpx 5rpx; background: transparent; font-size: 25rpx; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.word .remove-word, .reset-search { flex: none; color: #777; }
.reset-search { padding: 8rpx 17rpx; background: transparent; font-size: 28rpx; }
.hot-list { border-top: 18rpx solid var(--wall-background); padding: 14rpx 24rpx 0; }
.hot-heading { min-height: 70rpx; gap: 12rpx; }
.hot-heading .section-title { font-style: italic; }
.caption { color: #777; font-size: 23rpx; font-style: italic; }
.rank-row { width: 100%; min-height: 100rpx; background: transparent; padding: 0 4rpx; text-align: left; border-bottom: 1rpx solid #f0f0f0; border-radius: 0; }
.rank { width: 30rpx; flex: none; font-weight: 750; color: #888; }
.rank-1 { color: #d75047; } .rank-2 { color: #d47d34; } .rank-3 { color: #ad8a49; }
.excerpt { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 27rpx; color: #333; }
.views { flex: none; color: #777; font-size: 21rpx; }
.result { flex: 1; padding: 20rpx 22rpx; background: var(--wall-background); }
.discover-empty { min-height: 420rpx; display: flex; align-items: center; justify-content: center; }
</style>
