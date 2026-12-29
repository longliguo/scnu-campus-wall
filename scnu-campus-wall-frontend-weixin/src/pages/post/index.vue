<script setup lang="ts">
import { nextTick, shallowRef } from 'vue'
import { onLoad, onUnload, onPageScroll, onReachBottom, onShareAppMessage } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { chatApi } from '../../api/chat'
import { message, showError } from '../../api/client'
import type { Comment, Post } from '../../api/types'
import { usePagedList } from '../../composables/usePagedList'
import { requireSession } from '../../ui'
import CommentItem from './CommentItem.vue'
import PostContent from './PostContent.vue'
import ListState from '../../components/ListState.vue'
import CommentComposer from '../../components/CommentComposer.vue'
import WallEmpty from '../../components/WallEmpty.vue'
import WallIcon from '../../components/WallIcon.vue'

const id = shallowRef('')
const post = shallowRef<Post>()
const postError = shallowRef('')
const postLoading = shallowRef(false)
const scrolled = shallowRef(false)
let statusBar = 0
let navHeight = 52
// #ifdef MP-WEIXIN
statusBar = uni.getWindowInfo().statusBarHeight || 0
const capsule = uni.getMenuButtonBoundingClientRect()
navHeight = capsule.bottom + capsule.top - statusBar
// #endif
const sort = shallowRef<'heat' | 'time'>('heat')
const composing = shallowRef(false)
const reply = shallowRef<Comment>()
const busy = shallowRef(false)
const voting = shallowRef('')
const expandedThreads = shallowRef<string[]>([])
const replyLoading = shallowRef<string[]>([])
const replyErrors = shallowRef<Record<string, string>>({})
let replyGeneration = 0
const replyPreviewSize = 3
const loadedReplies = new Map<string, Pick<Comment, 'replies' | 'repliesHasMore' | 'repliesNextCursor'>>()
const { items, error, loading, hasMore, clear, load, retry } = usePagedList<Comment>(async (page, cursor) => {
  const result = await api.comments(id.value, sort.value, page, cursor)
  return { ...result, items: result.items.map(root => ({ ...root, ...loadedReplies.get(root.id) })) }
})

async function refresh() {
  if (!id.value) { postError.value = '帖子地址无效'; return }
  postLoading.value = true
  postError.value = ''
  try {
    updatePost(await api.post(id.value))
    await load()
  }
  catch (cause) { postError.value = message(cause) }
  finally { postLoading.value = false }
}

function changeSort(value: 'heat' | 'time') {
  if (sort.value === value) return
  sort.value = value
  resetReplyRequests()
  loadedReplies.clear()
  expandedThreads.value = []
  clear()
  void load()
}

async function toggle(kind: 'like' | 'favorite') {
  if (!post.value || busy.value || !requireSession()) return
  busy.value = true
  try {
    const status = await api.toggle(id.value, kind, kind === 'like' ? !post.value.liked : !post.value.favorited)
    updatePost({ ...post.value, ...status })
  } catch (cause) { showError(cause) }
  finally { busy.value = false }
}

function compose(comment?: Comment) {
  if (!requireSession()) return
  reply.value = comment
  composing.value = true
}

async function commentSent() {
  composing.value = false
  if (post.value) updatePost({ ...post.value, comments: post.value.comments + 1 })
  const target = reply.value
  resetReplyRequests()
  const generation = replyGeneration
  if (!target) {
    loadedReplies.clear()
    expandedThreads.value = []
    await load()
    return
  }
  loadedReplies.delete(target.rootCommentId || target.id)
  try {
    const thread = await api.commentThread(id.value, target.id)
    if (generation !== replyGeneration) return
    const exists = items.value.some(item => item.id === thread.id)
    items.value = exists ? items.value.map(item => item.id === thread.id ? thread : item) : [thread, ...items.value]
    setThreadExpanded(thread.id, false)
  } catch (cause) { showError(cause) }
}

function updatePost(updated: Post) {
  post.value = updated
  uni.$emit('campus-wall-post-reaction', updated)
}

function setThreadExpanded(thread: string, expanded: boolean) {
  expandedThreads.value = expanded
    ? [...new Set([...expandedThreads.value, thread])]
    : expandedThreads.value.filter(item => item !== thread)
}

function visibleReplies(thread: Comment) {
  return expandedThreads.value.includes(thread.id) ? thread.replies : thread.replies.slice(0, replyPreviewSize)
}

function resetReplyRequests() {
  replyGeneration++
  replyLoading.value = []
  replyErrors.value = {}
}

async function loadReplies(thread: Comment) {
  if (replyLoading.value.includes(thread.id) || !thread.repliesHasMore) return false
  const generation = replyGeneration
  replyLoading.value = [...replyLoading.value, thread.id]
  replyErrors.value = { ...replyErrors.value, [thread.id]: '' }
  try {
    const page = await api.replies(id.value, thread.id, thread.repliesNextCursor || undefined)
    if (generation !== replyGeneration) return false
    items.value = items.value.map(root => {
      if (root.id !== thread.id) return root
      const ids = new Set(root.replies.map(item => item.id))
      const appended = page.items.filter(item => {
        if (ids.has(item.id)) return false
        ids.add(item.id)
        return true
      })
      const state = { replies: [...root.replies, ...appended], repliesHasMore: page.hasMore,
        repliesNextCursor: page.nextCursor || null }
      loadedReplies.set(root.id, state)
      return { ...root, ...state }
    })
    setThreadExpanded(thread.id, true)
    return true
  } catch (cause) {
    if (generation === replyGeneration) replyErrors.value = { ...replyErrors.value, [thread.id]: message(cause) }
    return false
  } finally {
    if (generation === replyGeneration) replyLoading.value = replyLoading.value.filter(value => value !== thread.id)
  }
}

function report() {
  if (busy.value || !requireSession()) return
  uni.navigateTo({ url: '/pages/report/index?id=' + id.value })
}

async function vote(comment: Comment) {
  if (voting.value || !requireSession()) return
  voting.value = comment.id
  try {
    const reaction = await api.likeComment(id.value, comment.id, !comment.liked)
    items.value = items.value.map(root => {
      if (root.id === comment.id) return { ...root, ...reaction }
      if (!root.replies.some(item => item.id === comment.id)) return root
      const updated = { ...root, replies: root.replies.map(item => item.id === comment.id ? { ...item, ...reaction } : item) }
      if (loadedReplies.has(root.id)) loadedReplies.set(root.id, {
        replies: updated.replies, repliesHasMore: updated.repliesHasMore, repliesNextCursor: updated.repliesNextCursor,
      })
      return updated
    })
  } catch (cause) { showError(cause) }
  finally { voting.value = '' }
}

function back() {
  if (getCurrentPages().length > 1) uni.navigateBack()
  else uni.reLaunch({ url: '/pages/campus/index' })
}

async function openDirectMessage() {
  if (!post.value || !requireSession()) return
  try {
    const chat = await chatApi.create(post.value.authorId)
    uni.navigateTo({ url: '/pages/chat/index?id=' + chat.id })
  } catch (error) { showError(error) }
}

function share() {
  // #ifdef H5
  uni.setClipboardData({ data: window.location.href })
  // #endif
}

onPageScroll(({ scrollTop }) => {
  const solid = scrollTop > navHeight
  if (solid === scrolled.value) return
  scrolled.value = solid
  // #ifdef MP-WEIXIN
  uni.setNavigationBarColor({ frontColor: solid ? '#000000' : '#ffffff', backgroundColor: '#ffffff' })
  // #endif
})

onLoad(async options => {
  id.value = String(options?.id || '')
  const generation = replyGeneration
  await refresh()
  if (generation !== replyGeneration) return
  const target = String(options?.commentId || '')
  if (!target) return
  try {
    let thread = items.value.find(item => item.id === target || item.replies.some(child => child.id === target))
    if (!thread) {
      thread = await api.commentThread(id.value, target)
      if (generation !== replyGeneration) return
      items.value = [thread, ...items.value.filter(item => item.id !== thread!.id)]
    }
    const rootId = thread.id
    while (thread.repliesHasMore && thread.id !== target && !thread.replies.some(item => item.id === target)) {
      if (!await loadReplies(thread)) break
      if (generation !== replyGeneration) return
      thread = items.value.find(item => item.id === rootId)!
    }
    if (generation !== replyGeneration) return
    if (thread.id === target || thread.replies.some(item => item.id === target)) {
      setThreadExpanded(thread.id, true)
      await nextTick()
      // 通知直达评论时，在目标上方给自定义导航和状态栏留出空间。
      const query = uni.createSelectorQuery()
      query.select('.detail').boundingClientRect()
      query.select('#comment-' + target).boundingClientRect()
      query.exec(([page, row]) => {
        if (page && row && generation === replyGeneration) {
          uni.pageScrollTo({ scrollTop: Math.max(0, row.top - page.top - navHeight - 6), duration: 250 })
        }
      })
    }
  } catch (cause) { showError(cause) }
})
onUnload(() => { resetReplyRequests(); loadedReplies.clear() })
onReachBottom(() => { void load(false) })
onShareAppMessage(() => ({ title: post.value?.content.slice(0, 48) || '南海华师校园墙', path: `/pages/post/index?id=${id.value}` }))
</script>

<template>
  <view class="wall-page detail">
    <view class="wall-fixed detail-nav" :class="{ sky: !post?.images.length, solid: scrolled }"
      :style="{ height: navHeight + 'px', paddingTop: statusBar + 'px' }">
      <image v-if="!post?.images.length" class="sky-art" src="/static/wall/campus/sky.svg" mode="scaleToFill" aria-hidden="true" />
      <view class="nav-inner">
        <button class="back" aria-label="返回" @tap="back"><view class="back-icon" /></button>
        <view v-if="!post?.images.length && !scrolled" class="mascot" aria-hidden="true">
          <image class="girl" src="/static/wall/campus/girl.svg" mode="widthFix" />
          <image class="hands" src="/static/wall/campus/hands.svg" mode="widthFix" />
        </view>
        <text class="nav-title">帖子详情</text>
      </view>
    </view>
    <view v-if="!post?.images.length" :style="{ height: navHeight + 'px' }" />
    <ListState v-if="!post" :loading="postLoading" :error="postError" :empty="true" label="暂无帖子" @retry="refresh" />
    <template v-if="post">
      <PostContent :post="post" :busy="busy" @message="openDirectMessage" @report="report" />
      <view class="comments">
        <view class="row between comment-heading">
          <view class="comment-title row">
            <WallIcon name="post/comments" /><text>评论</text><text class="comment-count">{{ post.comments }}</text>
          </view>
          <view class="sort-group">
            <button class="sort" :class="{ picked: sort === 'heat' }" :aria-pressed="sort === 'heat'" @tap="changeSort('heat')">热度</button>
            <button class="sort" :class="{ picked: sort === 'time' }" :aria-pressed="sort === 'time'" @tap="changeSort('time')">时间</button>
          </view>
        </view>
        <view v-for="comment in items" :id="'comment-' + comment.id" :key="comment.id" class="comment-row">
          <CommentItem :comment="comment" @reply="compose" @vote="vote" />
          <view v-if="comment.replies.length" class="reply-panel">
            <view v-for="item in visibleReplies(comment)" :id="'comment-' + item.id" :key="item.id" class="nested">
              <CommentItem :comment="item" nested @reply="compose" @vote="vote" />
            </view>
            <text v-if="replyErrors[comment.id]" class="reply-error" role="alert">{{ replyErrors[comment.id] }}</text>
            <button v-if="comment.repliesHasMore" class="thread-toggle" :disabled="replyLoading.includes(comment.id)"
              @tap="loadReplies(comment)">
              {{ replyLoading.includes(comment.id) ? '加载中...' : replyErrors[comment.id] ? '加载失败，点击重试' : '查看更多回复' }}
            </button>
            <button v-if="comment.replies.length > replyPreviewSize" class="thread-toggle"
              @tap="setThreadExpanded(comment.id, !expandedThreads.includes(comment.id))">
              {{ expandedThreads.includes(comment.id) ? '收起回复' : '展开已加载回复' }}
            </button>
          </view>
        </view>
        <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" loading-label="评论正在拼命加载中..." @retry="retry" />
        <view v-else-if="!items.length" class="comment-empty"><WallEmpty scene="chat" label="还没有评论，来聊聊吧" /></view>
        <button v-if="hasMore && !loading && !error" class="link wide" :disabled="loading" @tap="load(false)">加载更多评论</button>
      </view>
      <view class="wall-fixed composer row">
        <button class="compose-input" aria-label="发表评论" @tap="compose()">
          <view class="input-hint row between"><text>写下你的评论…</text><WallIcon name="campus/plane" /></view>
        </button>
        <button class="reaction post-like" :class="{ liked: post.liked }" :aria-label="post.liked ? '取消点赞' : '点赞'"
          :disabled="busy" @tap="toggle('like')">
          <WallIcon :name="post.liked ? 'post/liked' : 'like'" /><text class="like-count">{{ post.likes }}</text>
        </button>
        <button class="reaction favorite" :class="{ saved: post.favorited }" :aria-label="post.favorited ? '取消收藏' : '收藏'"
          :disabled="busy" @tap="toggle('favorite')">
          <WallIcon :name="post.favorited ? 'post/saved' : 'star'" /><text>{{ post.favorited ? '已收藏' : '收藏' }}</text>
        </button>
        <button class="reaction" open-type="share" @tap="share"><WallIcon name="post/share" /><text>分享</text></button>
      </view>
      <CommentComposer v-if="composing" :post-id="id" :quote="reply" @close="composing = false" @sent="commentSent" />
    </template>
  </view>
</template>

<style scoped>
.detail {
  --detail-gutter: clamp(14px, 4.62vw, 18px); --wall-primary: #076bc7; --wall-muted: #627995;
  min-height: 100vh; padding-bottom: calc(61px + env(safe-area-inset-bottom)); background: #eaf4fc; color: #172f4b;
}
.detail-nav { top: 0; z-index: 10; color: #fff; background: linear-gradient(#12213d91, #14203955 70%, transparent); }
.detail-nav.sky { background: #389efa; }
.sky-art { position: absolute; left: 0; bottom: 0; width: 100%; height: 61px; pointer-events: none; }
.nav-inner { height: 100%; position: relative; display: flex; align-items: center; justify-content: center; }
.back { position: absolute; left: 6px; top: 50%; transform: translateY(-50%); width: 44px; height: 44px; background: transparent; padding: 6px; border-radius: 50%; }
.back-icon { width: 32px; height: 32px; border-radius: 50%; background: #ffffffdf; display: flex; align-items: center; justify-content: center; }
.back-icon::after { content: ''; width: 10px; height: 10px; border-left: 2px solid #194a78; border-bottom: 2px solid #194a78; transform: translateX(2px) rotate(45deg); }
.nav-title { font-size: 18px; line-height: 25px; letter-spacing: .3px; font-weight: 650; text-shadow: 0 1px 5px #1a2a52a6; }
.sky .nav-title { font-size: min(5.4vw, 21px); transform: skew(-8deg) rotate(-3deg); font-weight: 900; text-shadow: -2px 0 #2078cb, 2px 0 #2078cb, 0 -2px #2078cb, 0 3px #166dbe; }
@supports (paint-order: stroke fill) {
  .sky:not(.solid) .nav-title { paint-order: stroke fill; -webkit-text-stroke: 3.8px #2078cb; text-shadow: 0 3px #166dbe; }
}
.mascot { position: absolute; width: min(16vw, 62px); left: 19%; bottom: -1px; pointer-events: none; }
.girl, .hands { position: absolute; left: 0; bottom: 0; width: 100%; height: auto; }
.hands { bottom: -5px; left: 2%; width: 52%; }
.detail-nav.solid { background: #fff; color: #172f4b; box-shadow: 0 1px 5px #1b426518; }
.solid .sky-art { display: none; }
.solid .nav-title { transform: none; text-shadow: none; font-size: 18px; font-weight: 650; }

.comments { background: #fff; margin-top: 9px; padding: 0 var(--detail-gutter) 16px; }
.comment-heading { min-height: 52px; }
.comment-title { gap: 6px; font-size: 17px; font-weight: 700; }
.comment-title :deep(.wall-icon) { width: 23px; height: 23px; margin-left: -2px; }
.comment-count { color: var(--wall-primary); font-size: 14px; }
.sort-group { display: flex; }
.sort { position: relative; height: 44px; line-height: 44px; min-width: 44px; padding: 0 7px; border-radius: 0; font-size: 13px; color: var(--wall-muted); background: transparent; }
.sort.picked { color: var(--wall-primary); font-weight: 700; }
.sort.picked::before { content: ''; position: absolute; bottom: 6px; left: 14px; right: 14px; height: 3px; background: #2290f8; border-radius: 6px; }
.comment-empty { min-height: 210px; display: flex; align-items: center; justify-content: center; }
.comment-row { position: relative; padding: 4px 0 8px; }
.comment-row + .comment-row { padding-top: 12px; }
.comment-row + .comment-row::before { content: ''; position: absolute; top: 0; left: 44px; right: 0; height: 1px; background: #e8f0f8; }
.reply-panel { margin: 6px 0 2px 44px; padding-left: 11px; border-left: 2px solid #c3e0f9; }
.nested + .nested { margin-top: 9px; }
.reply-error { display: block; color: #b42318; font-size: 12px; }
.thread-toggle { background: transparent; color: var(--wall-primary); font-size: 12px; min-height: 44px; padding: 0 10px; }

.composer { bottom: 0; z-index: 9; gap: 4px; padding: 8px 12px calc(8px + env(safe-area-inset-bottom)) 15px; border-top: 1px solid #d5e9fa; background: #fff; box-shadow: 0 -4px 12px #315f8310; }
.compose-input { flex: 1; min-width: 0; height: 44px; padding: 2px 0; margin-right: 8px; border-radius: 24px; background: transparent; }
.input-hint { height: 40px; gap: 4px; padding: 0 11px 0 15px; border-radius: 24px; background: #f2f8ff; color: var(--wall-muted); border: 1px solid #d5e9fa; font-size: 14px; }
.input-hint text, .like-count { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.input-hint :deep(.wall-icon) { width: 25px; height: 23px; transform: rotate(-9deg); }
.reaction { display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 2px; padding: 0; margin: 0; height: 44px; min-width: 46px; background: transparent; font-size: 11.5px; line-height: 15px; font-weight: 550; color: #526e8d; }
.reaction :deep(.wall-icon) { width: 23px; height: 23px; }
.like-count { font-size: 12px; font-weight: 650; max-width: 64px; }
.liked { color: var(--wall-primary); }
.saved { color: #b9571c; }
@media (max-width: 365px) {
  .composer { gap: 1px; padding-left: 11px; padding-right: 8px; }
  .compose-input { margin-right: 4px; }
  .input-hint { padding: 0 9px 0 12px; font-size: 13px; }
}
@media (prefers-reduced-motion: no-preference) {
  .reaction :deep(.wall-icon), .input-hint :deep(.wall-icon) { transition: transform .32s cubic-bezier(.2,1.7,.4,1); }
  .reaction:active :deep(.wall-icon) { transform: scale(.8); }
  .liked :deep(.wall-icon), .saved :deep(.wall-icon) { animation: react .4s ease-out; }
  @keyframes react { from { transform: scale(.8) rotate(-9deg); } 48% { transform: scale(1.25) rotate(7deg); } to { transform: none; } }
  .compose-input:active :deep(.wall-icon) { transform: translate(4px, -3px) rotate(-20deg); }
}
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .compose-input:hover :deep(.wall-icon) { transform: translate(3px, -3px) rotate(-20deg); }
}
</style>
