<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../api/image-selection'
import { computed, shallowRef } from 'vue'
import { api } from '../api/community'
import { showError, upload } from '../api/client'
import Avatar from './Avatar.vue'
import WallSheet from './WallSheet.vue'
import WallIcon from './WallIcon.vue'

const props = defineProps<{ postId: string; quote?: { id: string; author: string; content: string; avatar?: string } }>()
const emit = defineEmits<{ close: []; sent: [] }>()
const content = shallowRef('')
const image = shallowRef('')
const uploaded = shallowRef('')
const saving = shallowRef(false)
const checking = shallowRef(false)
const uploading = shallowRef(false)
const title = computed(() => props.quote ? '回复评论' : '发表评论')
const limit = 500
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
  } }, active => { checking.value = active })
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
  if (saving.value || checking.value || uploading.value) return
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
  <WallSheet :title="title" :art="quote ? 'mascot/reply' : 'publish/mascot-write'" cancel @close="close">
    <view class="comment-dialog as-sheet">
      <view class="comment-draft">
        <view v-if="quote" class="quote-line">
          <view class="quote row">
            <Avatar :name="quote.author" :path="quote.avatar" />
            <text class="quote-name">{{ quote.author }}</text><text class="quote-body">{{ quote.content || '[图片]' }}</text>
          </view>
        </view>
        <textarea v-model="content" class="comment-input" :disabled="saving" :maxlength="limit" fixed :cursor-spacing="94"
          aria-label="评论内容" placeholder="发表你的看法…" placeholder-style="color:#637d95" />
        <view class="draft-foot row between">
          <image class="trace" src="/static/wall/sheet/trace.svg" mode="aspectFit" aria-hidden="true" />
          <text class="length"><text class="amount">{{ content.length }}</text> / {{ limit }}</text>
        </view>
      </view>
      <view class="controls row between">
        <view v-if="image" class="comment-picture">
          <image :src="image" mode="aspectFill" />
          <text class="upload-status">{{ uploading ? '上传中…' : uploaded ? '上传成功' : '发表时重试' }}</text>
          <button class="remove" :disabled="saving" aria-label="移除图片" @tap="removeImage"><text>×</text></button>
        </view>
        <button v-else class="choose-image row" :disabled="saving || checking" aria-label="添加评论图片" @tap="chooseImage">
          <WallIcon name="sheet/photo" />{{ checking ? '检查中…' : '添加图片' }}
        </button>
        <button class="sky-button send-comment" :loading="saving" :disabled="saving || checking || uploading || (!content.trim() && !image)" @tap="send">
          <WallIcon v-if="!saving" name="campus/plane" />发表
        </button>
      </view>
    </view>
  </WallSheet>
</template>

<style scoped>
.comment-draft { padding: 8px 12px 5px; background: linear-gradient(#fff 65%, #f9fcff); border: 1px solid #8bc4f6; box-shadow: 0 1px 5px #0876dd0c, 0 0 0 2px #ffffff99; border-radius: 16px; }
.comment-draft:focus-within { border-color: #4099ec; }
.comment-input { display: block; width: 100%; height: 69px; font-size: 16px; line-height: 23px; color: #152f4a; }
.quote-line { border-bottom: 1px dashed #cbe1f1; margin-bottom: 6px; padding-bottom: 5px; }
.quote { gap: 6px; font-size: 13px; line-height: 21px; color: #435f7d; }
.quote :deep(.avatar) { width: 22px; height: 22px; box-shadow: 0 0 0 1px #cce4ee; }
.quote-name, .quote-body { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.quote-name { flex: none; max-width: 38%; color: #095fae; font-weight: 650; }
.quote-body { flex: 1; min-width: 0; }
.trace { width: 92px; height: 21px; opacity: .5; }
.length { color: #54708d; font-size: 12px; line-height: 19px; font-variant-numeric: tabular-nums; }
.amount { color: #176cb2; font-weight: 650; font-size: 13px; }
.controls { margin-top: 13px; }
.choose-image { margin: 0; justify-content: center; min-height: 44px; gap: 6px; padding: 0 15px 0 12px; border-radius: 23px; color: #0766ae; background: #e9f6ff; font-size: 14px; font-weight: 600; box-shadow: inset 0 0 0 1px #d0e9fc; }
.choose-image :deep(.wall-icon) { width: 23px; height: 23px; }
.send-comment { width: 107px; min-height: 44px; font-size: 15px; }
.send-comment :deep(.wall-icon) { width: 21px; height: 19px; }
.comment-picture { position: relative; width: 80px; height: 54px; }
.comment-picture image { width: 100%; height: 100%; border-radius: 8px; }
.upload-status { position: absolute; bottom: 0; left: 0; right: 0; padding: 2px 3px; color: #fff; background: #0f2448b0; text-align: center; font-size: 11px; border-radius: 0 0 8px 8px; }
.remove { position: absolute; top: -12px; right: -14px; width: 36px; height: 36px; display: grid; place-items: center; background: transparent; padding: 0; }
.remove text { width: 22px; height: 22px; line-height: 21px; border-radius: 50%; color: #fff; background: #0f2448d9; font-size: 16px; }
</style>
