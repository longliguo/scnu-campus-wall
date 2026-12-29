<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { catAvatars } from '../../api/avatars'
import { chooseImages } from '../../api/image-selection'
import Avatar from '../../components/Avatar.vue'
import WallIcon from '../../components/WallIcon.vue'
import WallSheet from '../../components/WallSheet.vue'

const props = defineProps<{ current: string; original: string }>()
defineEmits<{ close: []; apply: [path: string] }>()
const draft = shallowRef(props.current)
const checking = shallowRef(false)
const cat = computed(() => catAvatars.find(item => item.path === draft.value))
const custom = computed(() => !cat.value && draft.value !== props.original)

function choose() {
  chooseImages({
    count: 1, sourceType: ['album'], sizeType: ['original'],
    success(result) {
      const paths = result.tempFilePaths
      draft.value = typeof paths === 'string' ? paths : paths[0] || draft.value
    },
  }, active => { checking.value = active })
}
</script>

<template>
  <WallSheet preview title="更换头像" art="mascot/camera" @close="$emit('close')">
    <template #preview>
      <view class="avatar-preview">
        <Avatar name="我" :local="draft" aria-label="头像预览" />
        <text aria-live="polite">{{ cat?.name || (custom ? '自定义头像' : '当前头像') }}</text>
      </view>
    </template>
    <view class="avatar-grid" role="group" aria-label="九款默认头像">
      <button v-for="item in catAvatars" :key="item.path" class="option" :class="{ chosen: draft === item.path }"
        :aria-pressed="draft === item.path" :disabled="checking" @tap="draft = item.path">
        <view class="face">
          <image class="cat" :src="item.path" mode="aspectFill" aria-hidden="true" />
          <image v-if="draft === item.path" class="mark" src="/static/wall/sheet/check.svg" aria-hidden="true" />
        </view>
        <text>{{ item.name }}</text>
      </button>
    </view>
    <button class="album" :class="{ chosen: custom }" :disabled="checking" @tap="choose">
      <view class="thumb">
        <template v-if="custom">
          <image class="cat" :src="draft" mode="aspectFill" />
          <image class="mark" src="/static/wall/sheet/check.svg" aria-hidden="true" />
        </template>
        <WallIcon v-else name="post/photo" />
      </view>
      <view>
        <text class="album-label">{{ custom ? '使用自己的图片' : '从相册上传' }}</text>
        <text class="detail">{{ custom ? '头像将按圆形区域展示' : 'PNG、JPEG、GIF，最大 5 MB' }}</text>
      </view>
      <view class="again row"><text v-if="custom">重选</text><WallIcon name="chevron" /></view>
    </button>
    <template #actions>
      <view class="sky-actions picker-actions">
        <button class="sky-secondary" @tap="$emit('close')">取消</button>
        <button class="sky-button apply" :disabled="checking" @tap="$emit('apply', draft)">{{ checking ? '正在读取…' : '使用此头像' }}</button>
      </view>
    </template>
  </WallSheet>
</template>

<style scoped>
.avatar-preview { display: flex; flex-direction: column; align-items: center; gap: 12px; color: #fff; font-size: 13px; }
.avatar-preview :deep(.avatar) { width: 94px; height: 94px; border: 4px solid #fff; border-radius: 50%; box-shadow: 0 3px 12px #0b2b4f25; }
.avatar-preview text { padding: 0 12px; border: 1px solid #ffffff41; border-radius: 18px; line-height: 26px; background: #153959b8; }
.avatar-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px 8px; padding: 8px 10px 6px; }
.option { display: flex; flex-direction: column; align-items: center; gap: 6px; width: 100%; padding: 2px 0; overflow: visible; color: #435a72; background: transparent; font-size: 13px; line-height: 17px; }
.face { position: relative; width: 80px; height: 80px; border-radius: 50%; border: 3px solid #fff; box-shadow: 0 2px 6px #30547321, 0 0 0 1px #e5effa; background: #fff; }
.cat { width: 100%; height: 100%; border-radius: 50%; }
.option.chosen { color: #0063bc; font-weight: 700; }
.chosen .face { box-shadow: 0 0 0 2.7px #0782e6, 0 0 0 6px #e3f5ff, 0 4px 10px #097bb526; }
.mark { position: absolute; right: -4px; bottom: -1px; width: 22px; height: 22px; padding: 1px; border: 2px solid #fff; border-radius: 50%; background: #0879dc; box-sizing: border-box; }
.album { display: flex; align-items: center; width: calc(100% - 6px); min-height: 67px; margin: 10px 3px 5px; gap: 12px; padding: 10px 13px; border-radius: 16px; border: 1px solid #d7e8f8; background: linear-gradient(110deg, #eff9ff, #f2f7fe); line-height: 1.42; text-align: left; }
.album.chosen { background: #e9f7ff; border-color: #067be5; }
.thumb { position: relative; flex: none; display: grid; place-items: center; width: 43px; height: 43px; border-radius: 12px; background: #dbeeff; }
.thumb :deep(.wall-icon) { width: 24px; height: 24px; }
.thumb .mark { width: 19px; height: 19px; }
.album-label { display: block; font-weight: 650; font-size: 15px; color: #133859; }
.detail { display: block; color: #4f6d8d; margin-top: 3px; font-size: 12px; }
.again { margin-left: auto; gap: 1px; color: #0569bd; font-size: 13px; white-space: nowrap; }
.again :deep(.wall-icon) { width: 15px; height: 15px; }
.picker-actions { position: relative; flex: none; margin: 10px 3px 0; }
@media (max-height: 790px), (max-width: 354px) {
  .face { width: 70px; height: 70px; }
  .avatar-grid { gap: 7px; padding-inline: 0; }
  .avatar-preview { gap: 6px; }
  .album { gap: 8px; padding: 7px 10px; margin-top: 7px; }
}
@media (max-height: 730px) {
  .face { width: 63px; height: 63px; }
  .avatar-preview :deep(.avatar) { width: 73px; height: 73px; }
  .option { gap: 4px; }
  .avatar-grid { row-gap: 4px; }
  .album { min-height: 60px; }
  .picker-actions { margin-top: 5px; }
}
@media (max-height: 650px) {
  .avatar-preview text { display: none; }
  .avatar-preview :deep(.avatar) { width: min(10vh, 54px); height: min(10vh, 54px); border-width: 2px; }
  .face { width: 57px; height: 57px; }
}
</style>
