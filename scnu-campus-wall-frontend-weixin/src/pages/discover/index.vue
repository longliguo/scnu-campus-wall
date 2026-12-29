<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { onLoad, onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { imageUrl } from '../../api/client'
import { usePagedList } from '../../composables/usePagedList'
import { usePostSync } from '../../composables/usePostSync'
import { openPost } from '../../ui'
import BottomNav from '../../components/BottomNav.vue'
import CampusHeader from '../../components/CampusHeader.vue'
import ListState from '../../components/ListState.vue'
import PostCard from '../../components/PostCard.vue'
import WallIcon from '../../components/WallIcon.vue'
import SearchHistory from './SearchHistory.vue'

const key = 'campus-wall-search'
const stored = uni.getStorageSync(key)
const history = shallowRef<string[]>(Array.isArray(stored) ? stored : [])
const query = shallowRef('')
const active = shallowRef('')
const focused = shallowRef(false)
const inputKey = shallowRef(0)
const { items: hot, loading: hotLoading, error: hotError, load: loadHot } = usePagedList(api.hot)
const rankings = computed(() => hot.value.map(post => ({
  id: post.id,
  excerpt: post.content.trim().replace(/\s+/g, ' '),
  thumbnail: imageUrl(post.images[0]),
  views: post.views.toLocaleString('en-US'),
})))
const { items, loading, error, hasMore, clear, load, retry } = usePagedList((page, cursor) => api.posts(page, '', active.value, cursor))
const empty = computed(() => !!active.value && !loading.value && !error.value && !items.value.length)
usePostSync(items)
usePostSync(hot)

function saveHistory(words: string[]) {
  history.value = words
  if (words.length) uni.setStorageSync(key, words)
  else uni.removeStorageSync(key)
}

watch(query, value => {
  if (!value && active.value) {
    active.value = ''
    clear()
  }
})

// H5 会节流 v-model 更新，回车和按钮都从提交事件读取当前输入。
function submitSearch(event: Event) {
  const { detail } = event as CustomEvent<{ value: { keyword: string } }>
  search(detail.value.keyword)
}

function search(value: string) {
  const keyword = value.trim()
  if (keyword.length > 60) {
    uni.showToast({ title: '搜索条件最多 60 个字符', icon: 'none' })
    return
  }
  if (keyword && Array.from(keyword).length < 2) {
    uni.showToast({ title: '请输入至少 2 个字符', icon: 'none' })
    return
  }
  focused.value = false
  // 结束本次编辑，避免尚未触发的输入事件覆盖清除或回填的文本。
  inputKey.value++
  active.value = query.value = keyword
  clear()
  if (!keyword) return
  saveHistory([keyword, ...history.value.filter(item => item !== keyword)].slice(0, 12))
  void load()
}

onLoad(options => { focused.value = options?.focus === '1' })
onShow(() => { if (!active.value) void loadHot() })
onPullDownRefresh(async () => { await (active.value ? load() : loadHot()); uni.stopPullDownRefresh() })
onReachBottom(() => { if (active.value) void load(false) })
</script>

<template>
  <view class="wall-page discover with-nav">
    <CampusHeader discover>
      <form @submit="submitSearch">
        <view class="search-field row">
          <WallIcon name="discover/search" />
          <input :key="inputKey" v-model="query" name="keyword" class="search-input" :focus="focused" confirm-type="search" maxlength="60"
            placeholder="搜索校园帖子" placeholder-style="color: #5e7692" aria-label="搜索校园帖子"
            @focus="focused = true" @blur="focused = false" @confirm="search($event.detail.value)" />
          <button v-if="query" class="reset-search" aria-label="清除关键词" @tap="search('')"><text>×</text></button>
          <button class="search-action" form-type="submit"><text>搜索</text></button>
        </view>
      </form>
    </CampusHeader>
    <view class="discover-body">
      <view v-if="active" class="result">
        <PostCard v-for="post in items" :key="post.id" :post="post" campus :keyword="active" @open="openPost" />
        <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
        <view v-else-if="empty" class="discover-empty">
          <image class="empty-guide" src="/static/wall/discover/empty.svg" mode="widthFix" aria-hidden="true" />
          <text class="empty-title">没找到相关帖子</text>
          <text>试试更短的关键词，或换个说法</text>
          <button class="edit-query row" @tap="focused = true"><WallIcon name="discover/edit" />修改关键词</button>
        </view>
        <button v-else-if="hasMore" class="link wide" @tap="load(false)">加载更多</button>
        <text v-else class="feed-end">我已经到底啦 (&gt;_&lt;)</text>
      </view>
      <template v-else>
        <SearchHistory v-if="history.length" :words="history" @select="search" @change="saveHistory" />
        <view class="hot-list">
          <view class="row hot-heading">
            <WallIcon name="campus/hot" /><text>校园热榜</text>
            <view class="row views-label"><WallIcon name="campus/eye" />浏览量</view>
          </view>
          <button v-for="(post, index) in rankings" :key="post.id" class="rank-row row" @tap="openPost(post.id)">
            <text class="rank" :class="'rank-' + (index + 1)">{{ index + 1 }}</text>
            <text class="excerpt" :class="{ leading: index < 3 }">{{ post.excerpt }}</text>
            <image v-if="post.thumbnail" class="hot-thumb" :src="post.thumbnail" mode="aspectFill" aria-hidden="true" />
            <text class="views">{{ post.views }}</text>
          </button>
          <ListState :loading="hotLoading" :error="hotError" :empty="!hot.length" label="暂无热门帖子" @retry="loadHot()" />
        </view>
      </template>
      <view class="backdrop" :class="{ visible: empty }" aria-hidden="true">
        <image class="scenery" src="/static/wall/campus/scenery.svg" mode="aspectFill" />
      </view>
    </view>
    <BottomNav active="discover" />
  </view>
</template>

<style scoped>
.discover { display: flex; flex-direction: column; min-height: 100vh; background: #eaf4fc; --wall-primary: #076dc2; --wall-muted: #637791; }
.search-field { position: relative; z-index: 1; height: 44px; margin: 0 12px; padding: 0 4px 0 13px; gap: 0; background: #fff; border: 1.5px solid #60aeff; border-radius: 25px; box-shadow: 0 0 0 2px #ffffffa8, 0 2px 5px #3982b92b; }
.search-field :deep(.wall-icon) { width: 21px; height: 21px; }
.search-input { flex: 1; min-width: 0; height: 42px; padding-left: 9px; font-size: 16px; color: #142e4b; }
.reset-search, .search-action { display: flex; flex: none; align-items: center; justify-content: center; height: 44px; padding: 0; background: transparent; color: #fff; border-radius: 22px; }
.reset-search { width: 44px; }
.reset-search text { width: 17px; height: 17px; line-height: 16px; border-radius: 50%; background: #7189a2; font-size: 16px; }
.search-action text { width: 66px; line-height: 34px; border-radius: 20px; font-weight: 700; font-size: 14px; letter-spacing: 1px; background: linear-gradient(125deg, #1595ee, #0563ce 88%); box-shadow: 0 2px 4px #1070ce2a; }
.discover-body { position: relative; z-index: 0; display: flex; flex-direction: column; flex: 1 0 auto; padding: 1px 12px 0; background: linear-gradient(#eaf4fc, #e0f0fd); }
.backdrop { position: absolute; inset: 0; z-index: -1; display: flex; flex-direction: column; overflow: hidden; pointer-events: none; opacity: .15; }
.backdrop.visible { position: relative; flex: 1 0 0px; margin: 16px -12px 0; opacity: .62; }
.scenery { flex: none; width: 100%; height: auto; aspect-ratio: 376 / 235; margin-top: auto; }
.hot-list { padding: 0 15px 5px; margin-bottom: 12px; background: linear-gradient(165deg, #fff3de, #fff9f5 60px, #fff 119px); border-radius: 18px; box-shadow: 0 2px 6px #285e9312, 0 0 0 1px #cce3f6; }
.hot-heading { height: 44px; gap: 5px; font-weight: 700; font-size: 17px; color: #a84814; }
.hot-heading :deep(.wall-icon) { width: 22px; height: 22px; }
.views-label { margin-left: auto; gap: 3px; font-size: 12px; font-weight: 400; color: #536d8a; }
.views-label :deep(.wall-icon) { width: 15px; height: 15px; }
.rank-row { width: 100%; height: 44px; gap: 10px; padding: 0; text-align: left; background: transparent; border-radius: 0; color: #1b334d; }
.rank-row + .rank-row::before { content: ''; position: absolute; top: 0; left: 31px; right: 0; height: 1px; background: #edf2f8; }
.rank { flex: none; width: 21px; height: 21px; line-height: 21px; text-align: center; color: #607a94; font-size: 16px; font-weight: 800; font-style: italic; }
.rank-1, .rank-2, .rank-3 { color: #fff; font-size: 15px; border-radius: 7px 7px 7px 2px; transform: skew(-7deg); box-shadow: 0 2px 4px #e03e1a29; }
.rank-1 { background: linear-gradient(140deg, #ff7972, #ee352b); }
.rank-2 { background: linear-gradient(140deg, #ffac5a, #f6631f); }
.rank-3 { background: linear-gradient(140deg, #ffcc45, #f49113); }
.excerpt { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 14.5px; line-height: 1.5; }
.leading { font-weight: 600; color: #192e4a; }
.hot-thumb { flex: none; width: 42px; height: 30px; border-radius: 6px; }
.views { flex: none; min-width: 34px; text-align: right; color: #536d8a; font-size: 13px; font-variant-numeric: tabular-nums; }
.discover-empty { display: flex; flex-direction: column; align-items: center; padding-top: min(8vh, 84px); font-size: 14px; line-height: 22px; color: #506c87; }
.empty-guide { width: min(51vw, 204px); height: auto; }
.empty-title { margin: 13px 0 7px; font-size: 18px; line-height: 26px; font-weight: 700; color: #172f4b; }
.edit-query { margin-top: 21px; height: 44px; padding: 0 21px; gap: 6px; font-size: 14px; font-weight: 700; color: #0764bb; background: #fff; box-shadow: 0 3px 8px #3389cd19, inset 0 0 0 1.25px #6bb8fb; border-radius: 24px; }
.edit-query :deep(.wall-icon) { width: 17px; height: 17px; }
.feed-end { display: block; padding: 4px 0 16px; text-align: center; font-size: 12px; color: #566e89; }
.discover-body :deep(.state .subtitle) { color: #1d3049; font-size: 15px; }
@media (max-width: 386px) {
  .hot-list { padding-inline: 13px; }
}
@media (max-width: 355px) {
  .search-action text { width: 60px; }
  .rank-row { gap: 7px; }
  .excerpt { font-size: 14px; }
  .hot-thumb { width: 36px; height: 28px; }
}
@media (max-height: 759px) {
  .discover-empty { padding-top: 5vh; }
  .empty-guide { width: 154px; }
  .empty-title { margin-top: 8px; }
  .edit-query { margin-top: 16px; }
}
@media (max-height: 460px) {
  .discover-empty { padding-top: 6px; }
  .empty-guide { width: min(25vh, 104px); }
  .empty-title { margin: 4px 0 2px; }
  .edit-query { margin-top: 8px; }
  .backdrop.visible { display: none; }
}
</style>
