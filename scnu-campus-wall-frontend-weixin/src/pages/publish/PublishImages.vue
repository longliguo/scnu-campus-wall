<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { showError, upload } from '../../api/client'
import { chooseImages } from '../../api/image-selection'
import WallIcon from '../../components/WallIcon.vue'

type Picture = { id: number; path: string; url: string; uploading: boolean }

const props = defineProps<{ disabled: boolean }>()
const emit = defineEmits<{ change: [urls: string[] | null] }>()
const limit = 9
const images = ref<Picture[]>([])
const checking = ref(false)
const failed = computed(() => images.value.filter(image => !image.uploading && !image.url).length)
let nextId = 0

// 按选图顺序提交，任何一张未传完或失败时都不允许漏图发布。
watch(() => checking.value ? null : images.value.map(image => image.url), urls => {
  emit('change', urls?.every(Boolean) ? urls : null)
})

function add() {
  chooseImages({
    count: limit - images.value.length,
    sizeType: ['compressed'],
    success(result) {
      const paths = typeof result.tempFilePaths === 'string' ? [result.tempFilePaths] : result.tempFilePaths
      if (props.disabled || images.value.length + paths.length > limit) return
      for (const path of paths) {
        const image = reactive({ id: nextId++, path, url: '', uploading: false })
        images.value.push(image)
        void uploadImage(image)
      }
    },
  }, active => { checking.value = active })
}

async function uploadImage(image: Picture) {
  if (image.uploading || props.disabled) return
  image.uploading = true
  try { image.url = await upload(image.path) }
  catch (error) { if (images.value.includes(image)) showError(error) }
  finally { image.uploading = false }
}

function preview(path: string) {
  uni.previewImage({ urls: images.value.map(image => image.path), current: path })
}
</script>

<template>
  <view class="pictures">
    <view class="images-head row">
      <WallIcon name="post/photo" /><text>配图</text>
      <text class="count">{{ images.length }} / {{ limit }}</text>
      <text v-if="failed" class="hint failed">{{ failed }} 张上传失败</text>
      <text v-else class="hint">每张不超过 5 MB</text>
    </view>
    <view class="images">
      <view v-for="(item, index) in images" :key="item.id" class="image-cell">
        <image class="picture" :src="item.path" mode="aspectFill" @tap="preview(item.path)" />
        <view v-if="item.uploading" class="upload-status"><view class="spinner" />上传中</view>
        <button v-else-if="!item.url" class="upload-status retry" @tap="uploadImage(item)">
          <WallIcon name="publish/retry" />点击重试
        </button>
        <button class="remove" :disabled="disabled" :aria-label="'移除第' + (index + 1) + '张图片'"
          @tap="images.splice(index, 1)"><text>×</text></button>
      </view>
      <button v-if="images.length < limit" class="add" :disabled="disabled || checking" @tap="add">
        <view class="plus" aria-hidden="true" />{{ checking ? '检查中' : '添加图片' }}
      </button>
    </view>
  </view>
</template>

<style scoped>
.images-head { height: 49px; gap: 6px; font-size: 15px; font-weight: 700; }
.images-head :deep(.wall-icon) { width: 19px; height: 19px; }
.count, .hint { color: #5c718b; font-size: 13px; font-weight: 400; }
.hint { margin-left: auto; font-size: 12px; }
.failed { color: #bf3548; }
.images { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 8px; }
.image-cell, .add { position: relative; width: 100%; aspect-ratio: 1; border-radius: 11px; }
.picture, .upload-status { position: absolute; inset: 0; width: 100%; height: 100%; border-radius: inherit; }
.add, .upload-status { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; padding: 0; font-size: 12px; line-height: 1.4; }
.add, .add[disabled] { color: #076dc2; background: #f1f8ff; border: 1px dashed #84b6df; }
.plus { position: relative; height: 24px; width: 24px; }
.plus::before, .plus::after { content: ''; position: absolute; top: 11px; left: 2px; width: 20px; height: 2px; background: currentColor; border-radius: 1px; }
.plus::after { transform: rotate(90deg); }
.upload-status { padding-top: 10px; background: #101b39a6; color: #fff; }
.retry { background: #2a132ba6; box-shadow: inset 0 0 0 1.5px #ec7180; }
.retry :deep(.wall-icon) { width: 21px; height: 21px; }
.spinner { width: 17px; height: 17px; border: 2px solid #fff; border-top-color: #ffffff55; border-radius: 50%; animation: spin .8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }
.remove { position: absolute; top: -8px; right: -7px; display: flex; align-items: center; justify-content: center; width: 38px; height: 38px; padding: 0; }
.remove, .remove[disabled] { background: transparent; }
.remove text { width: 18px; height: 18px; border-radius: 50%; background: #1b254ca6; color: #fff; font: 18px/18px Arial, sans-serif; }
@media (max-width: 365px) {
  .images { gap: 7px; }
  .upload-status { gap: 1px; padding-top: 13px; }
  .remove { width: 34px; height: 34px; }
}
@media (max-height: 755px) { .images-head { height: 43px; } }
@media (max-height: 680px) { .images-head { height: 38px; } }
</style>
