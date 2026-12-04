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
import WallSheet from '../../components/WallSheet.vue'
import type { Post } from '../../api/types'

const kind = shallowRef<'posts' | 'favorites'>('posts')
const removing = shallowRef('')
const selected = shallowRef<Post>()
const statusLabels = { WAITING: '待审核', PROCESSING: '审核中', PENDING: '待人工审核', APPROVED: '已通过', REJECTED: '未通过', ERROR: '审核异常' }
const statusMessages = { WAITING: '帖子已提交，等待审核。', PROCESSING: '帖子正在审核，请耐心等待。', PENDING: '帖子等待人工审核，请耐心等待。', APPROVED: '帖子已通过审核。', REJECTED: '该内容未通过审核', ERROR: '审核暂时异常，请稍后查看。' }
function showAudit(post: Post) { selected.value = post }
function open(id: string) {
  const post = items.value.find(item => item.id === id)
  if (post?.auditStatus && post.auditStatus !== 'APPROVED') showAudit(post)
  else openPost(id)
}
const { items, loading, error, hasMore, load, retry } = usePagedList((page, cursor) => kind.value === 'posts' ? api.ownPosts(page) : api.activity('favorites', page, cursor))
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
    <PostCard v-for="post in items" :key="post.id" :post="post" :removable="kind === 'posts' && post.auditStatus === 'APPROVED'" :show-audit="kind === 'posts'" :removing="!!removing"
      @open="open" @remove="confirmRemove" @audit="showAudit(post)" />
    <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
    <WallEmpty v-else-if="!items.length" :label="kind === 'posts' ? '还没有发布帖子~' : '您暂时还没有收藏帖子哦~'" />
    <button v-if="hasMore && !loading && !error" class="link wide" :disabled="loading" @tap="load(false)">加载更多</button>
    <text v-else-if="items.length && !loading && !error" class="end">我已经到底啦 (&gt;_&lt;)</text>
    <WallSheet v-if="selected?.auditStatus" :title="statusLabels[selected.auditStatus]" @close="selected = undefined">
      <text class="audit-reason" @touchmove.stop>{{ selected.auditStatus === 'REJECTED' ? selected.auditReason || statusMessages.REJECTED : statusMessages[selected.auditStatus] }}</text>
      <button class="audit-dismiss" @tap="selected = undefined">知道了</button>
    </WallSheet>
  </view>
</template>

<style scoped>
.activity { min-height: calc(100vh - 44px); padding: 20rpx 22rpx; }
.activity > .wall-empty { margin-top: 34vh; }
.end { display: block; padding: 43rpx 20rpx; text-align: center; color: #888; font-size: 24rpx; }
.audit-reason { display: block; max-height: 45vh; overflow-y: auto; white-space: pre-wrap; overflow-wrap: anywhere; color: #505050; font-size: 27rpx; line-height: 1.7; }
.audit-dismiss { margin: 28rpx 0; min-height: 88rpx; display: flex; justify-content: center; align-items: center; background: #f4f4f4; border-radius: 8rpx; color: #222; font-size: 28rpx; }
</style>
