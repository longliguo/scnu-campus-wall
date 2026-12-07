<script setup lang="ts">
import { shallowRef } from 'vue'
import { onShow, onPullDownRefresh, onShareAppMessage } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { session, message, setSession, showError } from '../../api/client'
import type { Profile } from '../../api/types'
import { clearBrowseCache, requireSession } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import BottomNav from '../../components/BottomNav.vue'
import ListState from '../../components/ListState.vue'
import ServiceSheet from '../../components/ServiceSheet.vue'
import WallIcon from '../../components/WallIcon.vue'

const profile = shallowRef<Profile>()
const pending = shallowRef(false)
const error = shallowRef('')
const loading = shallowRef(false)
const switching = shallowRef(false)
const counts = shallowRef<string[]>([])
const contact = shallowRef<{ label: string; icon: string; action: string }>()
let nativeHeader = 0
// #ifdef MP-WEIXIN
nativeHeader = uni.getMenuButtonBoundingClientRect().bottom + 8
// #endif
const records = [
  { label: '帖子', icon: 'bubble', url: '/pages/activity/index?kind=posts' },
  { label: '点赞', icon: 'like-active', url: '/pages/inbox/index?type=like' },
  { label: '评论', icon: 'comment-active', url: '/pages/inbox/index?type=comment' },
  { label: '收藏', icon: 'bookmark', url: '/pages/activity/index?kind=favorites' },
]
const menus = [
  [
    { label: '社区规范&小黑屋', icon: 'rules', action: 'rules' },
    { label: '分享好友', icon: 'share-active', action: 'share' },
    { label: '联系作者', icon: 'comment', action: 'contact' },
  ],
  [
    { label: '问题反馈', icon: 'help', action: 'feedback' },
    { label: '清除缓存', icon: 'trash-active', action: 'cache' },
  ],
]

async function refresh() {
  if (!session.value) { profile.value = undefined; counts.value = []; return }
  const token = session.value
  loading.value = true
  error.value = ''
  try {
    const result = await api.mine()
    if (token !== session.value) return
    profile.value = result
    const requests = [api.ownPosts(1), api.notices('like', 1), api.notices('comment', 1), api.activity('favorites', 1)]
    const pages = await Promise.allSettled(requests)
    if (token === session.value) {
      counts.value = pages.map(page => page.status === 'fulfilled'
        ? page.value.items.length + (page.value.hasMore ? '+' : '')
        : '—')
    }
  } catch (cause) {
    error.value = message(cause)
    if (!session.value) { profile.value = undefined; counts.value = [] }
  } finally { loading.value = false }
}

async function login(account: string) {
  if (pending.value) return
  pending.value = true
  try {
    await api.login(account)
    profile.value = undefined
    counts.value = []
    switching.value = false
    await refresh()
  } catch (cause) { showError(cause) }
  finally { pending.value = false }
}

function logout() {
  setSession('')
  profile.value = undefined
  counts.value = []
  error.value = ''
  switching.value = false
}

function go(url: string) {
  if (!requireSession()) return
  uni.navigateTo({ url })
}

function openMenu(item: { label: string; icon: string; action: string }) {
  const { action } = item
  if (action === 'cache') {
    uni.showModal({
      title: '清除缓存', content: '清除本机的搜索和分类浏览记录？',
      success(result) { if (result.confirm) clearBrowseCache() },
    })
    return
  }
  if (action === 'contact' || action === 'feedback') {
    contact.value = item
    return
  }
  if (action === 'share') {
    // #ifdef H5
    uni.setClipboardData({ data: window.location.origin + window.location.pathname + '#/pages/campus/index' })
    // #endif
    return
  }
  uni.navigateTo({ url: '/pages/support/index?section=' + action })
}

function feedback() {
  contact.value = undefined
  if (requireSession()) uni.navigateTo({ url: '/pages/support/index?section=feedback' })
}

onShow(refresh)
onPullDownRefresh(async () => { await refresh(); uni.stopPullDownRefresh() })
onShareAppMessage(() => ({ title: '南海华师校园墙', path: '/pages/campus/index' }))
</script>

<template>
  <view class="wall-page mine with-nav">
    <view class="profile-head" :style="{ paddingTop: nativeHeader + 'px' }">
      <view class="row identity">
        <Avatar class="profile-avatar" :name="profile?.nickname || '未登录'" :path="profile?.avatar" />
        <view class="identity-text">
          <view class="name-line"><text class="name">{{ profile?.nickname || '尚未登录' }}</text><text v-if="profile?.verification === 'verified'" class="verified-mark">校园认证</text></view>
          <text v-if="profile" class="user-id">用户ID：{{ profile.id }}</text>
          <text v-else class="muted">登录后查看个人记录</text>
        </view>
        <button v-if="profile" class="edit row" @tap="go('/pages/profile/index')">编辑资料<WallIcon name="chevron" /></button>
        <button v-else class="edit row" @tap="switching = true">登录<WallIcon name="chevron" /></button>
      </view>
      <view class="records">
        <button v-for="(item, index) in records" :key="item.label" class="record" @tap="go(item.url)">
          <view class="record-label row"><text>{{ item.label }}</text><WallIcon name="chevron" /></view>
          <text class="record-count">{{ counts[index] ?? '—' }}</text>
          <WallIcon class="record-decoration" :name="item.icon" />
        </button>
      </view>
    </view>
    <ListState v-if="session && !profile" :loading="loading" :error="error" :empty="true" label="正在读取个人资料" @retry="refresh" />
    <view class="menu-area">
      <view class="menu">
        <button class="menu-row" @tap="go('/pages/verification/index')">
          <WallIcon name="verify" /><text class="menu-label">校园认证</text>
          <text class="status">{{ profile?.verification === 'verified' ? '已模拟认证' : '未认证' }}</text>
          <WallIcon class="arrow" name="chevron" />
        </button>
      </view>
      <view v-for="(group, index) in menus" :key="index" class="menu">
        <button v-for="item in group" :key="item.label" class="menu-row"
          :open-type="item.action === 'share' ? 'share' : undefined" @tap="openMenu(item)">
          <WallIcon :name="item.icon" /><text class="menu-label">{{ item.label }}</text><WallIcon class="arrow" name="chevron" />
        </button>
      </view>
    </view>
  </view>
  <BottomNav active="mine" />
  <ServiceSheet v-if="contact" :title="contact.label" :icon="contact.icon" @close="contact = undefined">
    <button v-if="contact.action === 'feedback'" class="wall-action feedback-link" @tap="feedback">填写反馈</button>
  </ServiceSheet>
  <view v-if="switching" class="login-overlay" @tap="switching = false">
    <view class="login-sheet stack" @tap.stop>
      <view class="row between"><text class="subtitle">选择测试身份</text><button class="link" @tap="switching = false">关闭</button></view>
      <button class="secondary wide" :disabled="pending" @tap="login('student-a')">南海同学 A</button>
      <button class="secondary wide" :disabled="pending" @tap="login('student-b')">南海同学 B</button>
      <button v-if="session" class="link wide" :disabled="pending" @tap="logout">退出登录</button>
    </view>
  </view>
</template>

<style scoped>
.mine { min-height: 100vh; }
.profile-head { background: url("/static/wall/campus-library.svg") right top / 350rpx auto no-repeat, linear-gradient(135deg, #fff, var(--wall-soft)); }
.identity { padding: 26rpx 28rpx 18rpx; gap: 20rpx; }
.profile-avatar { width: 98rpx; height: 98rpx; }
.identity-text { flex: 1; min-width: 0; }
.name { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--wall-heading); font-size: 32rpx; font-weight: 760; }
.name-line { display: flex; align-items: center; gap: 6rpx; min-width: 0; }
.verified-mark { flex: none; padding: 2rpx 5rpx; border-radius: 4rpx; background: var(--wall-primary); color: #fff; font-size: 16rpx; line-height: 1.25; }
.user-id { display: inline-block; margin-top: 8rpx; border: 1rpx solid #ececec; border-radius: 18rpx; padding: 3rpx 13rpx; color: #777; font-size: 20rpx; }
.edit { flex: none; gap: 2rpx; min-height: 60rpx; padding: 0; color: #777; background: transparent; font-size: 22rpx; }
.edit .wall-icon { width: 20rpx; height: 20rpx; }
.records { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 38rpx; padding: 10rpx 38rpx 30rpx; }
.record { position: relative; overflow: hidden; display: flex; flex-direction: column; align-items: flex-start; width: 100%; min-width: 0; height: 126rpx; margin: 0; background: var(--wall-soft); text-align: left; border-radius: 13rpx; padding: 18rpx 18rpx 12rpx; }
.record-label { gap: 3rpx; color: #3c4147; font-size: 22rpx; white-space: nowrap; }
.record-label .wall-icon { width: 15rpx; height: 15rpx; }
.record-count { display: block; position: relative; z-index: 1; margin-top: 6rpx; font-size: 40rpx; line-height: 1.2; font-weight: 750; color: var(--wall-primary); }
.record-decoration { position: absolute; width: 72rpx; height: 72rpx; right: -18rpx; bottom: 10rpx; opacity: .28; }
.menu-area { padding: 26rpx 28rpx 0; }
.menu { background: #fff; border-radius: 10rpx; margin-bottom: 26rpx; padding: 0 26rpx; }
.menu-row { width: 100%; min-height: 105rpx; padding: 0 6rpx; display: flex; align-items: center; gap: 22rpx; text-align: left; background: transparent; color: #3c3e49; border-radius: 0; border-bottom: 1rpx solid #ececec; }
.menu-row:last-child { border-bottom: 0; }
.menu-row .wall-icon { width: 36rpx; height: 36rpx; }
.menu-row .arrow { width: 21rpx; height: 21rpx; }
.menu-label { flex: 1; min-width: 0; font-size: 29rpx; }
.status { color: #777; font-size: 23rpx; }
.login-overlay { position: fixed; z-index: 20; inset: 0; display: flex; align-items: flex-end; justify-content: center; background: #0006; }
.login-sheet { background: #fff; width: 100%; max-width: 520px; border-radius: 22rpx 22rpx 0 0; padding: 20rpx 24rpx calc(25rpx + env(safe-area-inset-bottom)); }
.feedback-link { margin-bottom: 30rpx; }
</style>
