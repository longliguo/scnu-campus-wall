<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../api/image-selection'
import { shallowRef } from 'vue'
import { api } from '../api/community'
import { showError, upload } from '../api/client'

const props = defineProps<{ postId: string; quote?: { id: string; author: string; content: string } }>()
const emit = defineEmits<{ close: []; sent: [] }>()
const content = shallowRef('')
const image = shallowRef('')
const uploaded = shallowRef('')
const saving = shallowRef(false)
const uploading = shallowRef(false)
let imageVersion = 0

function chooseImage() {
  chooseValidatedImages({ count: 1, sizeType: ['compressed'], async success(result) {
    image.value = typeof result.tempFilePaths === 'string' ? result.tempFilePaths : result.tempFilePaths[0] || ''
    uploaded.value = ''
    if (!image.value) return
    const version = ++imageVersion
    uploading.value = true
    try {
      const url = await upload(image.value)
      if (version === imageVersion) uploaded.value = url
    } catch (error) {
      if (version === imageVersion) showError(error)
    } finally {
      if (version === imageVersion) uploading.value = false
    }
  } })
}

function removeImage() {
  imageVersion++
  uploading.value = false
  image.value = uploaded.value = ''
}

function close() {
  if (!saving.value) emit('close')
}

async function send() {
  if (saving.value || uploading.value) return
  const body = content.value.trim()
  if (!body && !image.value) {
    uni.showToast({ title: '请输入评论或添加图片', icon: 'none' })
    return
  }
  saving.value = true
  try {
    if (image.value && !uploaded.value) uploaded.value = await upload(image.value)
    const result = await api.comment(props.postId, body, props.quote?.id, uploaded.value ? [uploaded.value] : [])
    if (result.status === 'REJECTED') { uni.showToast({ title: result.reason || '评论未通过审核', icon: 'none' }); return }
    if (result.status === 'WAITING' || result.status === 'PROCESSING' || result.status === 'PENDING' || result.status === 'ERROR') { uni.showToast({ title: '评论已提交，等待审核', icon: 'none' }); emit('close'); return }
    emit('sent')
  } catch (error) { showError(error) }
  finally { saving.value = false }
}
</script>

<template>
  <view class="comment-mask" @tap="close">
    <view class="comment-dialog" role="dialog" aria-label="发表评论" @tap.stop>
      <text class="dialog-title">发表评论</text>
      <view v-if="quote" class="quote"><text>@ {{ quote.author }}：</text><text>{{ quote.content }}</text></view>
      <view class="comment-draft">
        <textarea v-model="content" class="comment-input" :disabled="saving" maxlength="500" placeholder="发表你的看法..." />
        <view v-if="image" class="comment-picture">
          <image :src="image" mode="aspectFill" />
          <text v-if="uploading || uploaded" class="upload-status">{{ uploading ? '上传中...' : '✓ 上传成功' }}</text>
          <button class="remove" :disabled="saving" aria-label="移除图片" @tap="removeImage">×</button>
        </view>
        <button v-else class="choose-image" :disabled="saving" aria-label="添加评论图片" @tap="chooseImage">＋</button>
      </view>
      <button class="wall-action send-comment" :loading="saving" :disabled="saving || uploading" @tap="send">✓ 发表</button>
    </view>
  </view>
</template>

<style scoped>
.comment-mask { position: fixed; inset: 0; display: flex; align-items: center; justify-content: center; z-index: 22; background: #0004; }
.comment-dialog { width: 84%; max-width: 437px; max-height: 90vh; overflow: auto; background: #fff; border-radius: 8rpx; padding: 28rpx 43rpx 58rpx; }
.dialog-title { display: block; margin-bottom: 29rpx; color: #111; font-weight: 750; text-align: center; font-size: 29rpx; }
.quote { margin-bottom: 16rpx; color: #777; font-size: 22rpx; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.comment-draft { padding: 21rpx 24rpx 26rpx; background: #f7f7f7; }
.comment-input { display: block; width: 100%; height: 222rpx; font-size: 27rpx; }
.choose-image, .comment-picture { width: 150rpx; height: 150rpx; border-radius: 6rpx; }
.choose-image { margin-left: 0; margin-right: auto; padding: 0; display: flex; align-items: center; justify-content: center; background: var(--wall-soft); color: var(--wall-primary); font-size: 37rpx; }
.comment-picture { position: relative; }
.comment-picture image { width: 100%; height: 100%; border-radius: 6rpx; }
.upload-status { position: absolute; bottom: 0; left: 0; right: 0; padding: 3rpx 6rpx; color: #56d900; background: #0008; font-size: 20rpx; border-radius: 0 0 6rpx 6rpx; }
.remove { position: absolute; top: -8rpx; right: -8rpx; width: 36rpx; height: 36rpx; min-height: 0; line-height: 36rpx; padding: 0; border-radius: 50%; color: #fff; background: #ff250f; font-size: 30rpx; }
.send-comment { margin-top: 54rpx; }
</style>
