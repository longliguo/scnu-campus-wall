<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../../api/image-selection'
import { ref, shallowRef } from 'vue'
import { onLoad, onUnload } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { imageUrl, message, showError, upload } from '../../api/client'
import type { Post } from '../../api/types'
import { requireSession } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import ListState from '../../components/ListState.vue'

const reasons = ['其他原因', '广告营销', '侮辱谩骂', '垃圾信息', '诈骗', '骚扰', '色情暴力', '违法内容',
  '政治内容', '未成年人内容', '仇恨言论', '冒充他人']
const id = shallowRef('')
const post = shallowRef<Post>()
const type = shallowRef('')
const reason = shallowRef('')
const images = ref<{ path: string; url: string }[]>([])
const loading = shallowRef(false)
const saving = shallowRef(false)
const error = shallowRef('')
let returnTimer: ReturnType<typeof setTimeout> | undefined

async function load() {
  if (!id.value) { error.value = '帖子地址无效'; return }
  error.value = ''
  loading.value = true
  try { post.value = await api.reportTarget(id.value) }
  catch (cause) { error.value = message(cause) }
  finally { loading.value = false }
}

function chooseImages() {
  chooseValidatedImages({ count: 3 - images.value.length, sizeType: ['compressed'], success(result) {
    const paths = typeof result.tempFilePaths === 'string' ? [result.tempFilePaths] : result.tempFilePaths
    images.value.push(...paths.map(path => ({ path, url: '' })))
  } })
}

async function submit() {
  if (saving.value || !post.value || !requireSession()) return
  if (!type.value || !reason.value.trim()) {
    uni.showToast({ title: '请选择举报类型并填写描述', icon: 'none' })
    return
  }
  saving.value = true
  try {
    for (const image of images.value) {
      if (!image.url) image.url = await upload(image.path)
    }
    const result = await api.report(id.value, type.value, reason.value, images.value.map(item => item.url))
    uni.showToast({ title: result.created ? '已提交举报' : '你已举报过此帖', icon: 'none', duration: 900 })
    returnTimer = setTimeout(() => { uni.navigateBack({ fail: () => { saving.value = false } }) }, 900)
  } catch (cause) {
    saving.value = false
    showError(cause)
  }
}

onLoad(options => {
  id.value = String(options?.id || '')
  void load()
})
onUnload(() => { if (returnTimer) clearTimeout(returnTimer) })
</script>

<template>
  <view class="wall-page report-page">
    <ListState v-if="!post" :loading="loading" :error="error" :empty="true" label="暂无帖子" @retry="load" />
    <template v-else>
      <view class="report-card">
        <view class="row target"><text>举报</text><view class="author row"><Avatar :name="post.author" :path="post.avatar" /><text>{{ post.author }}</text><text v-if="post.authorVerified" class="verified-mark">校园认证</text></view><text>发表的</text><text class="target-tag">帖子</text></view>
        <view class="target-preview">
          <text class="excerpt">{{ post.content }}</text>
          <view v-if="post.images.length" class="target-images">
            <image v-for="(path, index) in post.images" :key="path + index" :src="imageUrl(path)" mode="aspectFill" />
          </view>
        </view>
      </view>
      <view class="report-card reason-card">
        <text class="label"><text class="required">*</text> 举报类型</text>
        <view class="reason-list">
          <button v-for="item in reasons" :key="item" class="reason" :class="{ picked: type === item }"
            :disabled="saving" @tap="type = item">{{ item }}</button>
        </view>
      </view>
      <view class="report-card">
        <text class="label"><text class="required">*</text> 举报描述</text>
        <textarea v-model="reason" class="description" maxlength="200" :disabled="saving" placeholder="请详细填写，以提高举报通过率" />
        <text class="limit">{{ reason.length }}/200</text>
      </view>
      <view class="report-card">
        <view class="row between"><text class="label">图片证据</text><text class="limit">最多上传3张</text></view>
        <view class="evidence-list">
          <view v-for="(item, index) in images" :key="item.path + index" class="evidence">
            <image :src="item.path" mode="aspectFill" />
            <button class="remove" :disabled="saving" aria-label="移除图片" @tap="images.splice(index, 1)">×</button>
          </view>
          <button v-if="images.length < 3" class="evidence add" :disabled="saving" @tap="chooseImages">
            <text class="add-symbol">＋</text><text>添加图片</text>
          </button>
        </view>
      </view>
      <button class="wall-action submit-report" :loading="saving" :disabled="saving" @tap="submit">提交</button>
    </template>
  </view>
</template>

<style scoped>
.report-page { min-height: calc(100vh - 44px); padding: 29rpx 28rpx 72rpx; background: var(--wall-background); }
.report-card { border-radius: 22rpx; background: #fff; padding: 25rpx 20rpx 28rpx; margin-bottom: 26rpx; }
.target { gap: 6rpx; flex-wrap: wrap; color: #575757; font-size: 26rpx; }
.target .author, .target-tag { color: #4c76b0; border: 1rpx solid #9eb1c8; padding: 2rpx 10rpx; border-radius: 21rpx; gap: 6rpx; }
.verified-mark { flex: none; padding: 2rpx 5rpx; border-radius: 4rpx; background: var(--wall-primary); color: #fff; font-size: 16rpx; line-height: 1.25; }
.target .avatar { width: 36rpx; height: 36rpx; }
.target-tag { border-radius: 6rpx; }
.target-preview { margin-top: 16rpx; border-radius: 20rpx; padding: 19rpx 20rpx; background: #f1f2f4; }
.excerpt { display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; overflow: hidden; color: #777; font-size: 25rpx; line-height: 1.45; }
.target-images, .evidence-list { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10rpx; margin-top: 12rpx; }
.target-images image { width: 100%; height: 116rpx; }
.label { display: block; color: #333; font-weight: 700; font-size: 26rpx; }
.required { color: #ef4335; }
.reason-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 18rpx; margin-top: 22rpx; }
.reason-card { padding: 30rpx 19rpx; }
.reason-card .label { color: #505050; font-size: 25rpx; }
.reason { display: flex; justify-content: center; align-items: center; width: 100%; min-width: 0; height: 64rpx; margin: 0; padding: 0 8rpx; border-radius: 9rpx; background: var(--wall-background); color: #737373; font-size: 23rpx; line-height: 1.2; }
.reason.picked { background: var(--wall-soft); color: var(--wall-primary); box-shadow: inset 0 0 0 2rpx #79a8e9; }
.description { width: 100%; height: 162rpx; border: 1rpx solid #dedede; border-radius: 8rpx; padding: 15rpx 19rpx; margin: 16rpx 0 5rpx; font-size: 26rpx; }
.limit { color: #777; font-size: 23rpx; }
.evidence-list { margin-top: 22rpx; }
.evidence { position: relative; width: 100%; height: 159rpx; border-radius: 5rpx; }
.evidence image { width: 100%; height: 100%; }
.add { display: flex; flex-direction: column; align-items: center; justify-content: center; background: var(--wall-background); color: #777; padding: 0; font-size: 22rpx; }
.add-symbol { font-size: 36rpx; }
.remove { position: absolute; top: 3rpx; right: 3rpx; width: 34rpx; padding: 0; border-radius: 50%; background: #333b; color: #fff; }
.submit-report { width: 100%; background: #f44336; border-radius: 48rpx; box-shadow: none; }
</style>
