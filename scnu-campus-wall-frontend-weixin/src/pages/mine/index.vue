<script setup lang="ts">
import { shallowRef } from 'vue'
import { onShow, onPullDownRefresh, onShareAppMessage } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { session, message, setSession, showError } from '../../api/client'
import { catAvatars } from '../../api/avatars'
import type { Profile } from '../../api/types'
import { clearBrowseCache, requireSession } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import BottomNav from '../../components/BottomNav.vue'
import ListState from '../../components/ListState.vue'
import ServiceSheet from '../../components/ServiceSheet.vue'
import SkyPage from '../../components/SkyPage.vue'
import IdentitySheet from './IdentitySheet.vue'
import WallIcon from '../../components/WallIcon.vue'

const profile = shallowRef<Profile>()
const pending = shallowRef(false)
const error = shallowRef('')
const loading = shallowRef(false)
const switching = shallowRef(false)
const counts = shallowRef<string[]>([])
const contact = shallowRef<'contact' | 'feedback'>()
const records = [
  { label: '帖子', icon: 'bubble', url: '/pages/activity/index?kind=posts' },
  { label: '点赞', icon: 'like-alert', url: '/pages/inbox/index?type=like' },
  { label: '评论', icon: 'comment-active', url: '/pages/inbox/index?type=comment' },
  { label: '收藏', icon: 'star-active', url: '/pages/activity/index?kind=favorites' },
]
const menus = [
  [
    { label: '社区规范与小黑屋', action: 'rules' },
    { label: '分享好友', action: 'share' },
    { label: '联系作者', action: 'contact' },
  ],
  [
    { label: '问题反馈', action: 'feedback' },
    { label: '清除缓存', action: 'cache' },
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

function openMenu(action: string) {
  if (action === 'cache') {
    uni.showModal({
      title: '清除缓存', content: '清除本机的搜索和分类浏览记录？',
      success(result) { if (result.confirm) clearBrowseCache() },
    })
    return
  }
  if (action === 'contact' || action === 'feedback') {
    contact.value = action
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
  <SkyPage title="个人中心" home="mine">
    <view class="sky-content mine">
      <view class="sky-card profile-head">
        <view class="row identity">
          <view class="portrait">
            <Avatar :name="profile?.nickname || '访客'" :path="profile?.avatar" :local="session ? '' : catAvatars[8].path" />
            <image class="spark" src="/static/wall/campus/spark.svg" aria-hidden="true" />
          </view>
          <view class="identity-text">
            <view class="name-line">
              <text class="name">{{ profile?.nickname || (session ? '个人资料' : '尚未登录') }}</text>
              <view v-if="profile?.verification === 'verified'" class="verified-mark row"><WallIcon name="campus/verified" />校园认证</view>
            </view>
            <text v-if="profile" class="user-id" selectable>用户 ID　{{ profile.id }}</text>
            <text v-else class="user-id">{{ session ? (loading ? '正在读取个人资料' : '个人资料加载失败') : '登录后查看个人记录' }}</text>
          </view>
          <button v-if="profile" class="edit row" @tap="go('/pages/profile/index')"><WallIcon name="sheet/edit" />编辑资料</button>
          <button v-else-if="!session" class="edit row" @tap="switching = true">登录<WallIcon name="chevron" /></button>
        </view>
        <view class="records">
          <button v-for="(item, index) in records" :key="item.label" class="record" @tap="go(item.url)">
            <text class="record-count">{{ counts[index] ?? '—' }}</text>
            <view class="record-label row"><WallIcon :name="item.icon" /><text>{{ item.label }}</text></view>
          </button>
        </view>
      </view>
      <ListState v-if="session && !profile" :loading="loading" :error="error" empty label="正在读取个人资料" @retry="refresh" />
      <button class="sky-card verify row" @tap="go('/pages/verification/index')">
        <view class="seal"><WallIcon name="account/shield" /></view><text>校园认证</text>
        <view class="status row">{{ profile?.verification === 'verified' ? '已模拟认证' : '未认证' }}<WallIcon name="chevron" /></view>
      </button>
      <view v-for="(group, index) in menus" :key="index" class="sky-card menu">
        <button v-for="item in group" :key="item.action" class="menu-row row"
          :open-type="item.action === 'share' ? 'share' : undefined" @tap="openMenu(item.action)">
          <view class="symbol" :class="item.action">
            <WallIcon :name="'account/' + (item.action === 'contact' ? 'author' : item.action)" />
          </view>
          <text class="menu-label">{{ item.label }}</text><WallIcon name="chevron" />
        </button>
      </view>
      <view class="tools row">
        <button @tap="openMenu('version')">版本信息</button>
        <button v-if="session" @tap="switching = true">切换测试身份</button>
      </view>
    </view>
  </SkyPage>
  <BottomNav active="mine" />
  <ServiceSheet v-if="contact" :feedback="contact === 'feedback'" @close="contact = undefined" @write="feedback" />
  <IdentitySheet v-if="switching" :pending="pending" :logged-in="!!session" @login="login" @logout="logout" @close="switching = false" />
</template>

<style scoped>
.mine .profile-head { padding: 18px 14px 12px; background: radial-gradient(ellipse 80% 130px at 100% -8%, #c9edff, transparent), linear-gradient(#f3fbff, #fff 55%); }
.identity { gap: 13px; }
.portrait { position: relative; flex: none; border: 3px solid #fff; border-radius: 50%; box-shadow: 0 0 0 1.5px #73c3ff, 0 2px 6px #3c88ca2f; }
.portrait :deep(.avatar) { width: 56px; height: 56px; }
.spark { position: absolute; right: -4px; bottom: 0; width: 22px; height: 22px; }
.identity-text { flex: 1; min-width: 0; }
.name-line { display: flex; align-items: center; gap: 6px; }
.name { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-weight: 750; font-size: 19px; line-height: 26px; }
.verified-mark { flex: none; gap: 2px; color: #116bb9; font-size: 11px; }
.user-id { display: block; color: #53718d; font-size: 12.5px; line-height: 1.5; margin-top: 4px; overflow-wrap: anywhere; }
.mine :deep(.wall-icon) { width: 15px; height: 15px; }
.edit { flex: none; font-size: 13px; color: #0667b9; border: 1px solid #a0d3fe; background: #ffffff99; gap: 4px; min-height: 35px; border-radius: 20px; padding: 0 10px; font-weight: 600; }
.records { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); margin-top: 17px; padding-top: 12px; border-top: 1px solid #e3eff8; }
.record { position: relative; display: flex; flex-direction: column; align-items: center; width: 100%; min-width: 0; margin: 0; background: transparent; border-radius: 0; padding: 0; }
.record + .record::before { content: ''; position: absolute; left: 0; top: 11px; width: 1px; height: 30px; background: #dfebf5; }
.record-label { justify-content: center; gap: 4px; font-size: 13px; line-height: 20px; color: #435d79; margin-top: 4px; }
.record-count { font-size: 21px; line-height: 27px; color: #153855; font-weight: 750; font-variant-numeric: tabular-nums; }
.mine .verify { width: 100%; gap: 12px; padding: 13px 14px; font-size: 15px; color: #192f49; font-weight: 650; background: linear-gradient(107deg, #f6fbff, #fff 59%, #e6f6ff); border: 1px solid white; }
.seal, .symbol { display: grid; place-items: center; flex: none; width: 32px; height: 32px; border-radius: 11px; background: #e4f2ff; }
.seal { background: linear-gradient(140deg, #54cbff, #0075eb); width: 38px; height: 38px; border-radius: 12px; box-shadow: 0 3px 7px #227fcb27; }
.seal :deep(.wall-icon) { width: 23px; height: 23px; }
.status { margin-left: auto; gap: 2px; font-size: 13px; font-weight: 500; color: #116bb9; }
.menu { padding: 1px 15px; }
.menu-row { width: 100%; min-height: 54px; padding: 0; gap: 11px; text-align: left; background: transparent; color: #192f49; border-radius: 0; }
.menu-row + .menu-row { border-top: 1px solid #eaf1f8; }
.symbol :deep(.wall-icon) { width: 19px; height: 19px; }
.share { background: #ddf6ee; }
.contact { background: #f0edff; }
.feedback { background: #fff0dd; }
.cache { background: #e5f5ff; }
.menu-label { flex: 1; min-width: 0; font-size: 15px; font-weight: 500; }
.tools { justify-content: center; gap: 0; margin: -4px auto 0; width: fit-content; padding: 0 7px; background: #ffffffd9; border-radius: 22px; }
.tools button { margin: 0; padding: 0 13px; font-size: 13px; line-height: 44px; color: #486888; background: transparent; }
.tools button + button::before { content: ''; position: absolute; left: 0; top: 15px; height: 14px; width: 1px; background: #bfd5e8; }
@media (max-width: 359px) {
  .identity { gap: 8px; }
  .portrait :deep(.avatar) { width: 45px; height: 45px; }
  .name { font-size: 16px; }
  .edit { padding: 0 7px; }
  .edit :deep(.wall-icon) { display: none; }
}
</style>
