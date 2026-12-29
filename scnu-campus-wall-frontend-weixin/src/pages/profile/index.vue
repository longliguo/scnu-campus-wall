<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { avatarUploadPath, defaultAvatar } from '../../api/avatars'
import { imageUrl, message, showError, upload } from '../../api/client'
import type { Profile } from '../../api/types'
import { requireSession } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import ListState from '../../components/ListState.vue'
import SkyPage from '../../components/SkyPage.vue'
import WallIcon from '../../components/WallIcon.vue'
import AvatarPicker from './AvatarPicker.vue'

const profile = shallowRef<Profile>()
const nickname = shallowRef('')
const selected = shallowRef('')
const uploaded = shallowRef('')
const picking = shallowRef(false)
const saving = shallowRef(false)
const loading = shallowRef(false)
const error = shallowRef('')
const original = computed(() => profile.value?.avatar ? imageUrl(profile.value.avatar) : defaultAvatar)
const changed = computed(() => !!selected.value || nickname.value.trim() !== profile.value?.nickname)

async function load() {
  loading.value = true
  error.value = ''
  try {
    profile.value = await api.mine()
    nickname.value = profile.value.nickname
  } catch (cause) { error.value = message(cause) }
  finally { loading.value = false }
}

function apply(path: string) {
  const next = path === original.value ? '' : path
  if (selected.value !== next) uploaded.value = ''
  selected.value = next
  picking.value = false
}

async function save() {
  if (!profile.value || !changed.value || !nickname.value.trim() || saving.value || !requireSession()) return
  saving.value = true
  try {
    if (selected.value && !uploaded.value) uploaded.value = await upload(await avatarUploadPath(selected.value))
    const result = await api.edit(nickname.value.trim(), uploaded.value || profile.value.avatar)
    if (result.status === 'REJECTED') { uni.showToast({ title: result.reason || '资料未通过审核', icon: 'none' }); return }
    if (result.status !== 'APPROVED') {
      await uni.redirectTo({ url: '/pages/mine/index' })
      uni.showToast({ title: '资料已提交，等待审核后生效', icon: 'none' })
      return
    }
    uni.setStorageSync('campus-wall-feed-dirty', true)
    if (getCurrentPages().length > 1) uni.navigateBack()
    else uni.reLaunch({ url: '/pages/mine/index' })
  } catch (cause) { showError(cause) }
  finally { saving.value = false }
}

onLoad(load)
</script>

<template>
  <SkyPage title="编辑资料" fallback="mine">
    <view class="sky-content profile">
      <ListState v-if="!profile" :loading="loading" :error="error" empty label="正在读取个人资料" @retry="load" />
      <template v-else>
        <view class="sky-card profile-fields" :class="{ picking }">
          <view class="cover"><image src="/static/wall/campus/scenery.svg" mode="widthFix" aria-hidden="true" /></view>
          <button class="change-avatar" :disabled="saving" aria-label="更换头像" @tap="picking = true">
            <view class="portrait">
              <Avatar :name="nickname" :path="profile.avatar" :local="selected" />
              <view class="camera"><WallIcon name="sheet/camera" /></view>
            </view>
            <text>更换头像</text>
          </button>
          <view class="nickname-field">
            <view class="row between"><text class="label">昵称</text><text class="count">{{ nickname.length }} / 24</text></view>
            <view class="nickname-box row">
              <!-- #ifdef MP-WEIXIN -->
              <input v-model="nickname" type="nickname" class="nickname" maxlength="24" :disabled="saving || picking" placeholder="填写昵称" aria-label="昵称" />
              <!-- #endif -->
              <!-- #ifndef MP-WEIXIN -->
              <input v-model="nickname" class="nickname" maxlength="24" :disabled="saving || picking" placeholder="填写昵称" aria-label="昵称" />
              <!-- #endif -->
              <WallIcon name="sheet/edit" />
            </view>
            <view class="hint row"><WallIcon name="sheet/info" />头像和昵称通过审核后更新。</view>
          </view>
        </view>
        <button class="sky-button save" :disabled="!changed || saving || !nickname.trim()" :loading="saving" @tap="save">保存</button>
        <AvatarPicker v-if="picking" :current="selected || original" :original="original" @close="picking = false" @apply="apply" />
      </template>
    </view>
  </SkyPage>
</template>

<style scoped>
.profile-fields { padding-bottom: 22px; }
.picking .change-avatar, .picking .nickname-field { visibility: hidden; }
.cover { position: relative; height: 119px; overflow: hidden; border-radius: 18px 18px 0 0; background: linear-gradient(#d4f3ff, #eef9ff); }
.cover image { width: 100%; position: absolute; left: 0; bottom: -32px; opacity: .84; }
.change-avatar { position: relative; display: flex; align-items: center; flex-direction: column; gap: 9px; width: 132px; margin: -54px auto 0; padding: 0; color: #076cc4; background: transparent; font-size: 14px; font-weight: 650; line-height: 1.55; }
.portrait { position: relative; border: 4px solid white; border-radius: 50%; box-shadow: 0 2px 6px #1766a42b; }
.portrait :deep(.avatar) { width: 93px; height: 93px; }
.camera { position: absolute; right: -2px; bottom: 0; width: 30px; height: 30px; border-radius: 50%; background: #1079dc; display: grid; place-items: center; box-shadow: 0 0 0 3px #fff; }
.camera :deep(.wall-icon) { width: 18px; height: 18px; }
.nickname-field { margin: 19px 18px 0; border-top: 1px solid #e3eff8; padding-top: 18px; }
.label { font-size: 16px; font-weight: 700; line-height: 1.55; }
.hint, .count { color: #546f8e; font-size: 13px; line-height: 1.6; }
.hint { margin-top: 13px; gap: 6px; }
.nickname-box { margin-top: 10px; height: 50px; padding: 0 13px; background: #f3f8fe; border: 1px solid #d9e9f8; border-radius: 12px; }
.nickname-box:focus-within { border-color: #2189e9; box-shadow: 0 0 0 2px #2693e815; }
.nickname { height: 46px; min-width: 0; flex: 1; color: #192f49; font-size: 16px; }
.nickname-field :deep(.wall-icon) { width: 17px; height: 17px; }
.save { margin: 24px 8px 0; width: calc(100% - 16px); }
</style>
