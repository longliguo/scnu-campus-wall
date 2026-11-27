<script setup lang="ts">
import { shallowRef } from 'vue'
import { onLoad, onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import { usePagedList } from '../../composables/usePagedList'
import { usePostSync } from '../../composables/usePostSync'
import { openPost } from '../../ui'
import PostCard from '../../components/PostCard.vue'
import ListState from '../../components/ListState.vue'
import WallEmpty from '../../components/WallEmpty.vue'

const kind = shallowRef<'posts' | 'favorites'>('posts')
const removing = shallowRef('')
const { items, loading, error, hasMore, load, retry } = usePagedList((page, cursor) => api.activity(kind.value, page, cursor))
usePostSync(items)

onLoad(query => {
  if (query?.kind === 'favorites') kind.value = 'favorites'
  uni.setNavigationBarTitle({ title: kind.value === 'posts' ? '我发布的' : '我收藏的' })
})
onShow(() => { void load() })
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
onReachBottom(() => { void load(false) })

function confirmRemove(id: string) {
  if (removing.value) return
  uni.showModal({
    title: '删除帖子',
    content: '删除后，该帖子将从校园、搜索和收藏列表移除。确定删除吗？',
    confirmText: '删除',
    success: async result => {
      if (!result.confirm || removing.value) return
      removing.value = id
      try { await api.removePost(id); uni.setStorageSync('campus-wall-feed-dirty', true); await load() }
      catch (error) { showError(error) }
      finally { removing.value = '' }
    },
  })
}
</script>

<template>
  <view class="wall-page activity">
    <PostCard v-for="post in items" :key="post.id" :post="post" :removable="kind === 'posts'" :removing="!!removing"
      @open="openPost" @remove="confirmRemove" />
    <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
    <WallEmpty v-else-if="!items.length" :label="kind === 'posts' ? '还没有发布帖子~' : '您暂时还没有收藏帖子哦~'" />
    <button v-if="hasMore && !loading && !error" class="link wide" :disabled="loading" @tap="load(false)">加载更多</button>
    <text v-else-if="items.length && !loading && !error" class="end">我已经到底啦 (&gt;_&lt;)</text>
  </view>
</template>

<style scoped>
.activity { min-height: calc(100vh - 44px); padding: 20rpx 22rpx; }
.activity > .wall-empty { margin-top: 34vh; }
.end { display: block; padding: 43rpx 20rpx; text-align: center; color: #888; font-size: 24rpx; }
</style>
