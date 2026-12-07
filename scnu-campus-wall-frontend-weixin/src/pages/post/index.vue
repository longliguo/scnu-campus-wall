<script setup lang="ts">
import { nextTick, shallowRef } from 'vue'
import { onLoad, onUnload, onReachBottom, onShareAppMessage } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { chatApi } from '../../api/chat'
import { imageUrl, message, showError } from '../../api/client'
import type { Comment, Post } from '../../api/types'
import { usePagedList } from '../../composables/usePagedList'
import { displayTime, relativeTime, requireSession } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import ListState from '../../components/ListState.vue'
import CommentComposer from '../../components/CommentComposer.vue'
import WallEmpty from '../../components/WallEmpty.vue'
import WallIcon from '../../components/WallIcon.vue'

const id = shallowRef('')
const post = shallowRef<Post>()
const postError = shallowRef('')
const postLoading = shallowRef(false)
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

function preview(index: number) {
  const urls = post.value?.images.map(imageUrl)
  if (urls?.length) uni.previewImage({ urls, current: urls[index] })
}

function previewComment(path: string) {
  uni.previewImage({ urls: [imageUrl(path)] })
}

function copyContact() {
  if (post.value?.contactAccount) uni.setClipboardData({ data: post.value.contactAccount })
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
      uni.pageScrollTo({ selector: '#comment-' + target, duration: 250 })
    }
  } catch (cause) { showError(cause) }
})
onUnload(() => { resetReplyRequests(); loadedReplies.clear() })
onReachBottom(() => { void load(false) })
onShareAppMessage(() => ({ title: post.value?.content.slice(0, 48) || '南海华师校园墙', path: `/pages/post/index?id=${id.value}` }))
</script>

<template>
  <view class="wall-page detail">
    <ListState v-if="!post" :loading="postLoading" :error="postError" :empty="true" label="暂无帖子" @retry="refresh" />
    <template v-if="post">
      <view class="post-section">
        <view class="row author-row">
          <Avatar :name="post.author" :path="post.avatar" />
          <view class="author"><view class="comment-byline"><text>{{ post.author }}</text><text v-if="post.authorVerified" class="owner-mark">校园认证</text></view><text class="muted">{{ relativeTime(post.createdAt) }}</text></view>
          <button class="post-like row" :class="{ liked: post.liked }" :aria-label="post.liked ? '取消点赞' : '点赞'"
            :disabled="busy" @tap="toggle('like')">
            <WallIcon :name="post.liked ? 'like-active' : 'like'" /><text class="like-count">{{ post.likes }}</text>
          </button>
        </view>
        <view class="post-body">
          <text class="body-copy post-content">{{ post.content }}</text>
          <view v-if="post.images.length" class="photos" :class="{ 'four-photos': post.images.length === 4 }">
            <image v-for="(path, index) in post.images" :key="path + index" :src="imageUrl(path)" mode="aspectFill" @tap="preview(index)" />
          </view>
          <view class="row between post-footer">
            <text class="wall-tag"># {{ post.categoryLabel }}</text>
            <view class="actions row">
              <button class="row" open-type="share" @tap="share"><WallIcon name="share" />分享</button>
              <button class="row" @tap="openDirectMessage"><WallIcon name="bubble" />私信</button>
              <button class="row" :disabled="busy" @tap="report"><WallIcon name="report" />举报</button>
              <button class="row" :class="{ liked: post.favorited }" :disabled="busy" @tap="toggle('favorite')">
                <WallIcon :name="post.favorited ? 'star-active' : 'star'" />{{ post.favorited ? '已收藏' : '收藏' }}
              </button>
            </view>
          </view>
        </view>
      </view>
      <view v-if="post.contactAccount" class="contact">
        <view class="contact-inner row between">
          <text class="contact-text">联系方式：{{ post.contactType === 'qq' ? 'QQ' : '微信' }} {{ post.contactAccount }}</text>
          <button class="link" @tap="copyContact">一键复制</button>
        </view>
      </view>
      <view class="comments">
        <view class="row between comment-heading">
          <text class="comment-title">评论（{{ post.comments }}）</text>
          <view class="sort-group">
            <button class="sort" :class="{ picked: sort === 'heat' }" @tap="changeSort('heat')">热度</button>
            <button class="sort" :class="{ picked: sort === 'time' }" @tap="changeSort('time')">时间</button>
          </view>
        </view>
        <view v-for="comment in items" :id="'comment-' + comment.id" :key="comment.id" class="comment-row">
          <Avatar :name="comment.author" :path="comment.avatar" />
          <view class="comment-main">
            <view class="comment-byline">
              <text class="comment-author">{{ comment.author }}</text>
              <text v-if="comment.postAuthor" class="owner-mark">楼主</text>
              <text v-if="comment.authorVerified" class="owner-mark">校园认证</text>
            </view>
            <text class="body-copy comment-copy">{{ comment.content }}</text>
            <image v-for="path in comment.images || []" :key="path" :src="imageUrl(path)" class="comment-image" mode="aspectFill" @tap="previewComment(path)" />
            <view class="row comment-meta">
              <text>{{ displayTime(comment.createdAt) }}</text><button class="reply" @tap="compose(comment)">回复</button>
              <button class="comment-like row" :class="{ liked: comment.liked }"
                :aria-label="comment.liked ? '取消评论点赞' : '点赞评论'" @tap="vote(comment)">
                <WallIcon :name="comment.liked ? 'like-active' : 'like'" /><text v-if="comment.likes">{{ comment.likes }}</text>
              </button>
            </view>
            <view v-if="comment.replies.length" class="reply-panel">
              <view v-for="item in visibleReplies(comment)" :id="'comment-' + item.id" :key="item.id" class="nested">
                <Avatar :name="item.author" :path="item.avatar" />
                <view class="comment-main">
                  <view class="comment-byline">
                    <text class="comment-author">{{ item.author }}</text>
                    <text v-if="item.postAuthor" class="owner-mark">楼主</text>
                    <text v-if="item.authorVerified" class="owner-mark">校园认证</text>
                    <template v-if="item.replyToAuthor">
                      <text class="reply-arrow" aria-hidden="true">▸</text>
                      <text class="comment-author">{{ item.replyToAuthor }}</text>
                      <text v-if="item.replyToPostAuthor" class="owner-mark">楼主</text>
                      <text v-if="item.replyToVerified" class="owner-mark">校园认证</text>
                    </template>
                  </view>
              <text class="body-copy comment-copy">{{ item.content }}</text>
              <image v-for="path in item.images || []" :key="path" :src="imageUrl(path)" class="comment-image" mode="aspectFill" @tap="previewComment(path)" />
              <view class="row comment-meta">
                <text>{{ displayTime(item.createdAt) }}</text><button class="reply" @tap="compose(item)">回复</button>
                <button class="comment-like row" :class="{ liked: item.liked }"
                  :aria-label="item.liked ? '取消评论点赞' : '点赞评论'" @tap="vote(item)">
                  <WallIcon :name="item.liked ? 'like-active' : 'like'" /><text v-if="item.likes">{{ item.likes }}</text>
                </button>
              </view>
                </view>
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
        </view>
        <ListState paginated v-if="loading || error" :loading="loading" :error="error" :empty="!items.length" label="" loading-label="评论正在拼命加载中..." @retry="retry" />
        <view v-else-if="!items.length" class="comment-empty"><WallEmpty label="还没有评论，来聊聊吧" /></view>
        <button v-if="hasMore && !loading && !error" class="link wide" :disabled="loading" @tap="load(false)">加载更多评论</button>
      </view>
      <view class="wall-fixed composer" @tap="compose()">
        <view class="row">
          <Avatar class="composer-avatar" name="当前用户" />
          <button class="compose-input">评论千万条，友善第一条...</button>
        </view>
      </view>
      <CommentComposer v-if="composing" :post-id="id" :quote="reply" @close="composing = false" @sent="commentSent" />
    </template>
  </view>
</template>

<style scoped>
.detail { min-height: calc(100vh - 44px); padding-bottom: calc(96rpx + env(safe-area-inset-bottom)); background: var(--wall-background); }
.post-section { background: #fff; padding: 22rpx 24rpx 18rpx; }
.author-row { gap: 14rpx; }
.author { flex: 1; min-width: 0; color: #333; font-size: 28rpx; }
.author text { display: block; }
.author .muted { color: #777; font-size: 22rpx; }
.post-like { align-self: flex-start; justify-content: center; flex: 0 0 110rpx; width: 110rpx; height: 58rpx; gap: 5rpx; padding: 0 8rpx; border: 1rpx solid #ececec; border-radius: 8rpx; color: #777; background: #fff; }
.post-body { padding-left: 82rpx; }
.post-content { display: block; margin: 12rpx 0 30rpx; font-size: 31rpx; line-height: 1.5; color: #121212; }
.photos { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8rpx; margin-bottom: 12rpx; }
.photos.four-photos { grid-template-columns: repeat(2, 1fr); width: 61%; }
.photos image { width: 100%; height: 150rpx; border-radius: 8rpx; }
.post-footer { gap: 8rpx; flex-wrap: wrap; }
.post-footer .wall-tag { background: var(--wall-soft); color: #2869b9; }
.like-count { min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.actions { gap: 12rpx; margin-left: auto; flex-wrap: wrap; justify-content: flex-end; }
.actions .row { gap: 3rpx; padding: 3rpx 0; min-height: 54rpx; color: #777; background: transparent; font-size: 22rpx; white-space: nowrap; }
.actions .wall-icon { width: 25rpx; height: 25rpx; }
.liked, .actions .liked { color: var(--wall-primary); }
.contact { padding: 18rpx; }
.contact-inner { padding: 0 20rpx; min-height: 72rpx; background: #fff; border-radius: 10rpx; }
.contact-text { min-width: 0; overflow-wrap: anywhere; }
.contact-inner .link { min-height: 65rpx; padding: 0; flex: none; font-size: 23rpx; }
.comments { padding: 10rpx 26rpx 0; }
.comment-heading { min-height: 100rpx; }
.comment-title { font-size: 29rpx; font-weight: 750; color: #1d1d1d; }
.sort-group { display: flex; gap: 2rpx; padding: 3rpx; background: #ebebeb; border-radius: 8rpx; }
.sort { min-height: 45rpx; padding: 0 18rpx; background: transparent; color: #333; font-size: 21rpx; font-weight: 650; border-radius: 6rpx; }
.sort.picked { background: white; color: #2c78cf; }
.comment-empty { min-height: 420rpx; display: flex; align-items: center; justify-content: center; }
.comment-row { display: flex; align-items: flex-start; gap: 14rpx; margin: 16rpx 0 38rpx; }
.comment-row > .avatar { width: 59rpx; height: 59rpx; }
.comment-main { flex: 1; min-width: 0; }
.comment-byline { display: flex; align-items: center; gap: 6rpx; min-width: 0; }
.comment-author { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #888; font-size: 23rpx; }
.owner-mark { flex: none; padding: 2rpx 5rpx; border-radius: 4rpx; background: var(--wall-primary); color: #fff; font-size: 16rpx; line-height: 1.25; }
.reply-arrow { flex: none; color: #999; font-size: 20rpx; }
.comment-copy { display: block; margin-top: 7rpx; color: #111; font-size: 28rpx; line-height: 1.45; }
.comment-meta { color: #8c8c8c; font-size: 22rpx; gap: 14rpx; }
.comment-image { width: 148rpx; height: 148rpx; margin: 8rpx 0; border-radius: 5rpx; }
.reply-panel { border-radius: 8rpx; background: #fff; padding: 18rpx 16rpx 8rpx; margin-top: 10rpx; }
.nested { display: flex; align-items: flex-start; gap: 13rpx; padding-bottom: 15rpx; }
.nested > .avatar { width: 41rpx; height: 41rpx; }
.nested .comment-copy { font-size: 26rpx; }
.reply-error { display: block; color: #b42318; font-size: 24rpx; }
.thread-toggle { min-height: 88rpx; padding: 6rpx 0 12rpx 54rpx; background: transparent; color: #858585; font-size: 22rpx; }
.reply { padding: 9rpx 5rpx; background: transparent; color: #858585; font-size: 22rpx; }
.comment-like { margin-left: auto; min-width: 53rpx; min-height: 46rpx; justify-content: flex-end; padding: 7rpx 8rpx; background: transparent; color: #777; font-size: 22rpx; gap: 4rpx; }
.comment-like .wall-icon { width: 26rpx; height: 26rpx; }
.comment-like.liked { color: var(--wall-primary); }
.composer { bottom: 0; z-index: 9; background: #fff; border-top: 1rpx solid #eee; padding: 12rpx 22rpx calc(12rpx + env(safe-area-inset-bottom)); }
.composer-avatar { width: 50rpx; height: 50rpx; }
.compose-input { flex: 1; min-width: 0; height: 62rpx; padding: 0 28rpx; display: flex; align-items: center; border-radius: 40rpx; background: #f0f0f0; color: #777; font-size: 25rpx; }
</style>
