<script setup lang="ts">
import { shallowRef } from 'vue'
import { onLoad, onPullDownRefresh, onReachBottom } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import type { Notice } from '../../api/types'
import { usePagedList } from '../../composables/usePagedList'
import { useInboxSummary } from '../../composables/useInboxSummary'
import CommentComposer from '../../components/CommentComposer.vue'
import ListState from '../../components/ListState.vue'
import NoticeCard from '../../components/NoticeCard.vue'
import WallEmpty from '../../components/WallEmpty.vue'

const type = shallowRef<'like' | 'comment'>('comment')
const reply = shallowRef<Notice>()
const { refresh } = useInboxSummary()
const { items, loading, error, hasMore, load, retry } = usePagedList((page, cursor) => api.notices(type.value, page, false, cursor))

onLoad(async query => {
  type.value = query?.type === 'like' ? 'like' : 'comment'
  uni.setNavigationBarTitle({ title: type.value === 'like' ? '我收到的点赞' : '我收到的回复和评论' })
  await load()
  const newest = items.value[0]
  if (!error.value && newest) {
    try {
      await api.markNoticesRead(type.value, newest.id)
      await refresh(true)
    } catch (cause) { showError(cause) }
  }
})
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
onReachBottom(() => { void load(false) })
</script>

<template>
  <view class="wall-page notice-page">
    <NoticeCard v-for="notice in items" :key="notice.id" :notice="notice" @reply="reply = $event" />
    <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" @retry="retry" />
    <WallEmpty v-else-if="!items.length" :label="type === 'like' ? '您暂时还没有被点赞消息~' : '您暂时还没有被评论消息~'" />
    <button v-else-if="hasMore" class="link wide" @tap="load(false)">加载更多</button>
    <text v-else class="end">我已经到底啦 (&gt;_&lt;)</text>
    <CommentComposer v-if="reply?.commentId && reply.postId" :post-id="reply.postId"
      :quote="{ id: reply.commentId, author: reply.actor, content: reply.content }"
      @close="reply = undefined" @sent="reply = undefined" />
  </view>
</template>

<style scoped>
.notice-page { min-height: calc(100vh - 44px); padding: 20rpx 14rpx; background: #f3f3f3; }
.notice-page > .wall-empty { margin-top: 34vh; }
.end { display: block; padding: 35rpx; text-align: center; font-size: 24rpx; color: #8e8e8e; }
</style>
