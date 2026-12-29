<script setup lang="ts">
import { shallowRef } from 'vue'
import { onLoad, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import type { Notice } from '../../api/types'
import { usePagedList } from '../../composables/usePagedList'
import { useInboxSummary } from '../../composables/useInboxSummary'
import SkyPage from '../../components/SkyPage.vue'
import CommentComposer from '../../components/CommentComposer.vue'
import ListState from '../../components/ListState.vue'
import NoticeCard from '../../components/NoticeCard.vue'
import WallEmpty from '../../components/WallEmpty.vue'

const type = shallowRef<'like' | 'comment'>('comment')
const reply = shallowRef<Notice>()
const { refresh } = useInboxSummary()
const { items, loading, error, hasMore, load, retry } = usePagedList(async (page, cursor) => {
  const result = await api.notices(type.value, page, false, cursor)
  const newest = result.items[0]
  if (page === 1 && newest) {
    await api.markNoticesRead(type.value, newest.id)
    await refresh(true)
  }
  return result
})

onLoad(async query => {
  type.value = query?.type === 'like' ? 'like' : 'comment'
  await load()
})
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
onReachBottom(() => { void load(false) })
</script>

<template>
  <SkyPage :title="type === 'like' ? '收到的点赞' : '评论与回复'">
    <view class="sky-content notice-page">
      <NoticeCard v-for="notice in items" :key="notice.id" :notice="notice" @reply="reply = $event" />
      <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
      <view v-else-if="!items.length" class="sky-empty"><WallEmpty :scene="type === 'like' ? 'like' : 'chat'" :label="type === 'like' ? '暂时还没有收到点赞' : '暂时还没有收到评论或回复'" /></view>
      <button v-else-if="hasMore" class="link wide" @tap="load(false)">加载更多</button>
      <text v-else class="sky-end">我已经到底啦 (&gt;_&lt;)</text>
    </view>
    <CommentComposer v-if="reply?.commentId && reply.postId" :post-id="reply.postId"
      :quote="{ id: reply.commentId, author: reply.actor, avatar: reply.avatar, content: reply.content }"
      @close="reply = undefined" @sent="reply = undefined" />
  </SkyPage>
</template>

<style scoped>
.sky-empty { display: grid; place-items: center; padding: 9vh 0 30px; }
</style>
