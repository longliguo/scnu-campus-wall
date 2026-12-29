<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { onLoad, onShow, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import { usePagedList } from '../../composables/usePagedList'
import { usePostSync } from '../../composables/usePostSync'
import { openPost } from '../../ui'
import SkyPage from '../../components/SkyPage.vue'
import WallIcon from '../../components/WallIcon.vue'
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
const title = computed(() => kind.value === 'posts' ? '我发布的' : '我收藏的')
const warning = computed(() => selected.value?.auditStatus === 'REJECTED' || selected.value?.auditStatus === 'ERROR')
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
  <SkyPage :title="title" fallback="mine" :muted-scenery="!!items.length">
    <view class="sky-content activity">
      <PostCard v-for="post in items" :key="post.id" :post="post" campus :removable="kind === 'posts'"
        :show-audit="kind === 'posts'" :removing="!!removing" @open="open" @remove="confirmRemove" @audit="showAudit(post)" />
      <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
      <view v-else-if="!items.length" class="records-empty">
        <WallEmpty :scene="kind === 'favorites' ? 'fave' : undefined" :label="kind === 'posts' ? '还没有发布帖子~' : '您暂时还没有收藏帖子哦~'" />
      </view>
      <button v-else-if="hasMore" class="link wide" @tap="load(false)">加载更多</button>
      <text v-else class="sky-end">我已经到底啦 (&gt;_&lt;)</text>
    </view>
    <WallSheet v-if="selected?.auditStatus" :title="statusLabels[selected.auditStatus]" status :warning="warning" @close="selected = undefined">
      <view class="audit-panel row" :class="{ warning }">
        <image class="audit-art" mode="aspectFit" aria-hidden="true"
          :src="warning ? '/static/wall/mascot/audit.svg' : selected.auditStatus === 'APPROVED' ? '/static/wall/publish/mascot-fly.svg' : '/static/wall/mascot/pending.svg'" />
        <view class="audit-copy">
          <view class="sheet-title row">
            <WallIcon :name="warning ? 'sheet/alert' : selected.auditStatus === 'APPROVED' ? 'audit-approved' : 'sheet/wait'" />
            <text>{{ statusLabels[selected.auditStatus] }}</text>
          </view>
          <text class="audit-reason" @touchmove.stop>{{ selected.auditStatus === 'REJECTED' ? selected.auditReason || statusMessages.REJECTED : statusMessages[selected.auditStatus] }}</text>
        </view>
      </view>
      <button class="sky-button audit-dismiss" @tap="selected = undefined">知道了</button>
    </WallSheet>
  </SkyPage>
</template>

<style scoped>
.records-empty { padding: 13vh 0 20px; }
.audit-panel { align-items: center; gap: 12px; min-height: 138px; padding: 18px 0 7px; }
.audit-art { flex: none; width: min(32vw, 129px); height: 99px; }
.audit-copy { flex: 1; min-width: 0; }
.sheet-title { min-height: 27px; gap: 6px; font-size: 20px; line-height: 1.4; color: #115eaa; font-weight: 750; padding-right: 38px; }
.sheet-title :deep(.wall-icon) { width: 22px; height: 22px; }
.warning .sheet-title { color: #b8392e; }
.audit-reason { display: block; max-height: 42vh; margin-top: 8px; overflow-y: auto; overscroll-behavior: contain; white-space: pre-wrap; overflow-wrap: anywhere; word-break: break-word; color: #334d69; font-size: 14.5px; line-height: 1.68; }
.audit-dismiss { margin: 3px 2px 4px; width: calc(100% - 4px); }
@media (max-width: 359px) {
  .audit-panel { gap: 7px; }
  .audit-art { width: 27vw; }
  .sheet-title { font-size: 17px; }
}
</style>
