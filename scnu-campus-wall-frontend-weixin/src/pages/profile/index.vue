<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../../api/image-selection'
import { computed, shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError, upload } from '../../api/client'
import { requireSession } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import WallIcon from '../../components/WallIcon.vue'

const nickname = shallowRef('')
const avatar = shallowRef('')
const selected = shallowRef('')
const saving = shallowRef(false)
const ready = shallowRef(false)
const initialNickname = shallowRef('')
const initialAvatar = shallowRef('')
const changed = computed(() => ready.value && (nickname.value.trim() !== initialNickname.value
  || avatar.value !== initialAvatar.value || !!selected.value))

async function load() {
  try {
    const profile = await api.mine()
    nickname.value = profile.nickname
    avatar.value = profile.avatar
    initialNickname.value = profile.nickname
    initialAvatar.value = profile.avatar
    ready.value = true
  } catch (error) { showError(error) }
}

function choose() {
  chooseValidatedImages({ count: 1, sizeType: ['compressed'], success(result) {
    selected.value = typeof result.tempFilePaths === 'string' ? result.tempFilePaths : result.tempFilePaths[0] || ''
  } })
}

async function save() {
  if (!changed.value || !nickname.value.trim() || saving.value || !requireSession()) return
  saving.value = true
  try {
    if (selected.value) {
      avatar.value = await upload(selected.value)
      selected.value = ''
    }
    const result = await api.edit(nickname.value, avatar.value)
    if (result.status === 'REJECTED') { uni.showToast({ title: result.reason || '资料未通过审核', icon: 'none' }); return }
    if (result.status === 'WAITING' || result.status === 'PROCESSING' || result.status === 'PENDING' || result.status === 'ERROR') { uni.showToast({ title: '资料已提交，等待审核后生效', icon: 'none' }); uni.redirectTo({ url: '/pages/mine/index' }); return }
    uni.navigateBack()
  } catch (error) { showError(error) }
  finally { saving.value = false }
}

onLoad(load)
</script>

<template>
  <view class="wall-page profile">
    <view class="profile-fields">
      <button class="profile-row row between" :disabled="saving || !ready" @tap="choose">
        <text class="label">头像</text>
        <image v-if="selected" :src="selected" class="preview" mode="aspectFill" />
        <Avatar v-else :name="nickname" :path="avatar" />
        <WallIcon name="chevron" />
      </button>
      <view class="profile-row row between">
        <text class="label">昵称</text>
        <!-- #ifdef MP-WEIXIN -->
        <input v-model="nickname" type="nickname" class="nickname" maxlength="24" :disabled="saving || !ready" placeholder="填写昵称" />
        <!-- #endif -->
        <!-- #ifndef MP-WEIXIN -->
        <input v-model="nickname" class="nickname" maxlength="24" :disabled="saving || !ready" placeholder="填写昵称" />
        <!-- #endif -->
        <WallIcon name="chevron" />
      </view>
    </view>
    <button v-if="!ready" class="link wide" @tap="load">重新加载</button>
    <button v-else class="wall-action save" :disabled="!changed || saving || !nickname.trim()" :loading="saving" @tap="save">保存</button>
  </view>
</template>

<style scoped>
.profile { min-height: calc(100vh - 44px); background: #f1f5f8; padding-top: 20rpx; }
.profile-fields { background: #fff; }
.profile-row { min-height: 113rpx; width: 100%; gap: 7rpx; padding: 0 24rpx 0 29rpx; border-radius: 0; border-bottom: 1rpx solid #f6f6f6; background: #fff; }
.label { flex: 1; text-align: left; font-weight: 700; color: #111; }
.nickname { flex: 2; min-width: 0; color: #777; text-align: right; font-size: 26rpx; }
.preview { width: 72rpx; height: 72rpx; border-radius: 50%; }
.profile-row .wall-icon { width: 19rpx; height: 19rpx; }
.save { margin-top: 112rpx; border-radius: 50rpx; }
.save[disabled] { background: #ccc; color: #555; box-shadow: none; }
</style>
