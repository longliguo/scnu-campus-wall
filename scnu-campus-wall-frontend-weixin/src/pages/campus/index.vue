<script lang="ts">
import type { Category, Post } from '../../api/types'
import type { ListSnapshot } from '../../composables/usePagedList'

let cachedFeed: { category: string; list: ListSnapshot<Post>; categories: Category[]; hot: Post[] } | undefined
</script>

<script setup lang="ts">
import { computed, nextTick, shallowRef } from 'vue'
import { onHide, onUnload, onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import { usePagedList } from '../../composables/usePagedList'
import { categoryIcon, openPost } from '../../ui'
import BottomNav from '../../components/BottomNav.vue'
import CampusHeader from '../../components/CampusHeader.vue'
import ListState from '../../components/ListState.vue'
import PostCard from '../../components/PostCard.vue'
import HotStrip from '../../components/HotStrip.vue'
import WallEmpty from '../../components/WallEmpty.vue'
import WallIcon from '../../components/WallIcon.vue'

const storageKey = 'campus-wall-category'
const category = shallowRef(String(uni.getStorageSync(storageKey) || ''))
const restored = cachedFeed?.category === category.value ? cachedFeed : undefined
const categories = shallowRef<Category[]>(restored?.categories ?? [])
const filters = computed(() => [
  { code: '', label: '全部', icon: 'campus/all' },
  ...categories.value.map(({ code, label }) => ({ code, label, icon: categoryIcon(code) })),
])
const filterAnchor = shallowRef('')
const hot = shallowRef<Post[]>(restored?.hot ?? [])
let shown = false
let leavingTab = false
const { items, error, loading, hasMore, load, clear, snapshot, retry } = usePagedList((page, cursor) => api.posts(page, category.value, '', cursor), restored?.list)
const fadeScenery = computed(() => items.value.length > 1 || !!items.value[0]?.images.length)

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

function openSearch() { uni.reLaunch({ url: '/pages/discover/index?focus=1' }) }
function cacheFeed() {
  if (leavingTab) return
  const list = snapshot()
  if (list.page > 0) cachedFeed = { category: category.value, list, categories: categories.value, hot: hot.value }
}
function leaveTab() {
  cacheFeed()
  leavingTab = true
}
onHide(cacheFeed)
function syncPostReaction(updated: Post) {
  const apply = (posts: Post[]) => posts.map(item => item.id === updated.id ? {
    ...item, views: updated.views, likes: updated.likes, comments: updated.comments, liked: updated.liked,
    favorited: updated.favorited, authorVerified: updated.authorVerified,
  } : item)
  items.value = apply(items.value)
  hot.value = apply(hot.value)
}
uni.$on('campus-wall-post-reaction', syncPostReaction)
onUnload(() => {
  uni.$off('campus-wall-post-reaction', syncPostReaction)
  cacheFeed()
})
onShow(async () => {
  const firstShow = !shown
  shown = true
  const changed = uni.getStorageSync('campus-wall-feed-dirty')
  if (changed || firstShow) {
    if (changed) uni.removeStorageSync('campus-wall-feed-dirty')
    await refresh()
    // 切回校园会重建分类栏，等按钮渲染后再定位，避免每次手动切换都滚动。
    if (firstShow && categories.value.some(item => item.code === category.value)) {
      await nextTick()
      filterAnchor.value = 'filter-' + category.value
    }
  }
})
onPullDownRefresh(async () => { await refresh(); uni.stopPullDownRefresh() })
onReachBottom(() => { void load(false) })
</script>

<template>
  <view class="wall-page campus with-nav">
    <CampusHeader>
      <button class="search row" aria-label="搜索帖子" @tap="openSearch">
        <view class="search-icon"><WallIcon name="search" /></view>
        <text>搜索帖子</text>
        <view class="arrows" aria-hidden="true" />
      </button>
    </CampusHeader>
    <HotStrip v-if="hot.length" :posts="hot" @open="openPost" />
    <scroll-view scroll-x class="filters" :scroll-into-view="filterAnchor" :show-scrollbar="false" aria-label="帖子分类">
      <view class="filter-items">
        <button v-for="item in filters" :key="item.code" class="filter" :id="'filter-' + item.code"
          :class="{ current: category === item.code }" :aria-pressed="category === item.code" @tap="filter(item.code)">
          <view class="filter-label row">
            <WallIcon :name="item.icon" /><text>{{ item.label }}</text>
            <image v-if="category === item.code" class="spark" src="/static/wall/campus/spark.svg" aria-hidden="true" />
          </view>
        </button>
      </view>
    </scroll-view>
    <view class="feed">
      <image class="campus-scenery" :class="{ faded: fadeScenery }" src="/static/wall/campus/scenery.svg" mode="aspectFill" aria-hidden="true" />
      <PostCard v-for="post in items" :key="post.id" :post="post" campus @open="openPost" />
      <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
      <view v-else-if="!items.length" class="feed-empty"><WallEmpty label="这个分区还没有帖子" /></view>
      <button v-if="hasMore && !loading && !error" class="link wide" :disabled="loading" @tap="load(false)">加载更多</button>
      <text v-else-if="items.length && !loading && !error" class="feed-end">我已经到底啦 (&gt;_&lt;)</text>
    </view>
  </view>
  <BottomNav active="campus" @leave="leaveTab" />
</template>

<style scoped>
.campus { display: flex; flex-direction: column; min-height: 100vh; background: #eaf4fc; --wall-primary: #076dc2; --wall-muted: #637791; --wall-border: #e9f0f7; }
.search { position: relative; z-index: 1; height: 39px; margin: 0 12px; padding: 0 14px 0 5px; gap: 9px; border: 1.5px solid #59aaff; border-radius: 22px; background: #fff; box-shadow: 0 2px 5px #3982b932, 0 0 0 2px #ffffff85; color: #076dc2; font-size: 15px; font-weight: 700; letter-spacing: .7px; }
.search-icon { display: flex; align-items: center; justify-content: center; width: 28px; height: 28px; border-radius: 50%; background: linear-gradient(145deg, #3bbafc, #1374df); }
.search-icon :deep(.wall-icon) { width: 20px; height: 20px; filter: brightness(0) invert(1); }
.arrows { display: flex; gap: 1px; margin-left: auto; }
.arrows::before, .arrows::after { content: ''; width: 5px; height: 5px; border: solid #7cb4de; border-width: 2px 2px 0 0; transform: rotate(45deg); }
.filters { display: block; flex: none; width: 100%; height: 53px; white-space: nowrap; mask-image: linear-gradient(90deg, #000 calc(100% - 14px), transparent); }
/* #ifdef H5 */
.filters :deep(.uni-scroll-view) { scrollbar-width: none; }
/* #endif */
.filter-items { display: inline-flex; align-items: center; gap: 6px; height: 53px; padding: 0 13px 0 12px; vertical-align: top; }
.filter { flex: none; display: flex; align-items: center; min-width: 44px; height: 44px; overflow: visible; padding: 0; background: transparent; color: #47617c; font-size: 14px; font-weight: 550; }
.filter-label { position: relative; height: 32px; gap: 4px; padding: 0 6px; border-radius: 11px; background: #fbfdff; border: 1px solid #ffffffd6; }
.filter-label :deep(.wall-icon) { width: 15px; height: 15px; }
.filter.current { color: #fff; font-weight: 700; }
.current .filter-label { background: linear-gradient(125deg, #279ff6, #1270df); border-color: transparent; box-shadow: 0 3px 7px #2789dd38; }
.current :deep(.wall-icon) { filter: brightness(0) invert(1); }
.spark { position: absolute; width: 17px; height: 17px; top: -7px; right: -5px; }
.feed { position: relative; z-index: 0; flex: 1 0 auto; padding: 1px 11px 0; background: linear-gradient(#eaf4fc, #dfeffc); }
@media (max-width: 344px) {
  .feed { padding-inline: 9px; }
}
.campus-scenery { position: absolute; z-index: -1; bottom: 0; left: 0; width: 100%; height: auto; aspect-ratio: 376 / 235; max-height: 100%; pointer-events: none; opacity: .6; }
.campus-scenery.faded { opacity: .15; }
.feed-empty { min-height: 190px; display: flex; align-items: center; justify-content: center; }
.feed-empty :deep(.wall-empty) { color: #637791; gap: 7px; font-size: 12px; }
.feed-empty :deep(.empty-image) { width: 98px; height: 98px; }
.feed :deep(.state) { margin-top: 14px; padding: 16px; border-radius: 16px; }
.feed :deep(.state .subtitle) { color: #1d3049; font-weight: 650; font-size: 15px; }
.feed :deep(.loading-more) { color: #637791; }
.feed-end { display: block; color: #637791; text-align: center; padding: 14px; font-size: 12px; }
</style>
