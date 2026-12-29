<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../../api/image-selection'
import { computed, ref, shallowRef } from 'vue'
import { onLoad, onUnload } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { imageUrl, message, showError, upload } from '../../api/client'
import type { Post } from '../../api/types'
import { requireSession } from '../../ui'
import SkyPage from '../../components/SkyPage.vue'
import WallIcon from '../../components/WallIcon.vue'
import Avatar from '../../components/Avatar.vue'
import ListState from '../../components/ListState.vue'

const reasons = [
  { label: '其他原因', icon: 'other', tint: '#ebf1ff' },
  { label: '广告营销', icon: 'advert', tint: '#fff0d9' },
  { label: '侮辱谩骂', icon: 'insult', tint: '#ffeaee' },
  { label: '垃圾信息', icon: 'spam', tint: '#e0f4fa' },
  { label: '诈骗', icon: 'fraud', tint: '#ffebe4' },
  { label: '骚扰', icon: 'harass', tint: '#eeebff' },
  { label: '色情暴力', icon: 'violence', tint: '#ffe9ee' },
  { label: '违法内容', icon: 'illegal', tint: '#e6f3ff' },
  { label: '政治内容', icon: 'politics', tint: '#e0f6f1' },
  { label: '未成年人内容', icon: 'minor', tint: '#fff0da' },
  { label: '仇恨言论', icon: 'hate', tint: '#ffebf6' },
  { label: '冒充他人', icon: 'fake', tint: '#e9edff' },
]
const id = shallowRef('')
const post = shallowRef<Post>()
const type = shallowRef('')
const reason = shallowRef('')
const images = ref<{ path: string; url: string }[]>([])
const targetPictures = computed(() => post.value?.images.map(imageUrl) || [])
const evidencePaths = computed(() => images.value.map(item => item.path))
const loading = shallowRef(false)
const checking = shallowRef(false)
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
    if (saving.value || paths.length + images.value.length > 3) return
    images.value.push(...paths.map(path => ({ path, url: '' })))
  } }, active => { checking.value = active })
}

function preview(urls: string[], index = 0) {
  uni.previewImage({ urls, current: urls[index] })
}

async function submit() {
  if (saving.value || checking.value || !post.value || !requireSession()) return
  if (!type.value || !reason.value.trim()) {
    uni.showToast({ title: '请选择举报类型并填写描述', icon: 'none' })
    return
  }
  saving.value = true
  try {
    for (const image of images.value) {
      if (!image.url) image.url = await upload(image.path)
    }
    const result = await api.report(id.value, type.value, reason.value.trim(), images.value.map(item => item.url))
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
  <SkyPage title="举报帖子" fallback="campus" muted-scenery>
    <view class="sky-content report-page">
      <ListState v-if="!post" :loading="loading" :error="error" empty label="暂无帖子" @retry="load" />
      <template v-else>
        <view class="sky-card report-card target row">
          <view class="target-text">
            <view class="author row">
              <Avatar :name="post.author" :path="post.avatar" />
              <text class="author-name">{{ post.author }}</text>
              <view v-if="post.authorVerified" class="verified-mark row"><WallIcon name="campus/verified" />校园认证</view>
            </view>
            <text class="excerpt">{{ post.content || '[图片]' }}</text>
          </view>
          <button v-if="targetPictures.length" class="cover" aria-label="预览原帖图片" @tap="preview(targetPictures)">
            <image :src="targetPictures[0]" mode="aspectFill" />
            <text v-if="targetPictures.length > 1" class="total">{{ targetPictures.length }} 张</text>
          </button>
        </view>
        <view class="sky-card report-card reason-card">
          <image class="clouds" src="/static/wall/sheet/clouds.svg" mode="scaleToFill" aria-hidden="true" />
          <view class="row type-head">
            <image class="trail" src="/static/wall/sheet/trail.svg" mode="aspectFit" aria-hidden="true" />
            <text class="sky-mark">举报类型</text><text class="required">*</text><text class="limit">单选</text>
            <image class="guard" src="/static/wall/mascot/report.svg" mode="aspectFit" aria-hidden="true" />
          </view>
          <view class="reason-list" role="radiogroup" aria-label="举报类型">
            <button v-for="item in reasons" :key="item.icon" class="reason" :class="{ picked: type === item.label }"
              role="radio" :aria-checked="type === item.label" :disabled="saving" @tap="type = item.label">
              <view class="orb" :style="{ backgroundColor: item.tint }"><WallIcon :name="'report/' + item.icon" /></view>
              <text>{{ item.label }}</text>
              <view v-if="type === item.label" class="tick"><WallIcon name="sheet/check" /></view>
            </button>
          </view>
        </view>
        <view class="sky-card report-card description-card">
          <view class="row"><text class="sky-mark">举报描述</text><text class="required">*</text></view>
          <view class="description-box">
            <textarea v-model="reason" class="description" maxlength="200" :disabled="saving" :cursor-spacing="50"
              aria-label="举报描述" placeholder="请说明这条帖子存在的问题" placeholder-style="color:#607b97" />
            <text class="limit"><text class="amount">{{ reason.length }}</text> / 200</text>
          </view>
          <view class="row between"><text class="label">图片证据</text><text class="limit">选填 · 最多 3 张</text></view>
          <view class="evidence-list row">
            <view v-for="(item, index) in images" :key="item.path + index" class="evidence">
              <image :src="item.path" mode="aspectFill" :aria-label="'预览证据 ' + (index + 1)" @tap="preview(evidencePaths, index)" />
              <button class="remove" :disabled="saving || checking" :aria-label="'移除证据 ' + (index + 1)" @tap="images.splice(index, 1)"><text>×</text></button>
            </view>
            <button v-if="images.length < 3" class="evidence add" :disabled="saving || checking" @tap="chooseImages">
              <view class="plus" /><text>{{ checking ? '检查中' : '添加图片' }}</text>
            </button>
          </view>
        </view>
        <button class="sky-button submit-report" :loading="saving" :disabled="saving || checking" @tap="submit">
          <WallIcon v-if="!saving" name="report/flag" />{{ saving ? '提交中…' : '提交举报' }}
        </button>
      </template>
    </view>
  </SkyPage>
</template>

<style scoped>
.report-page .report-card { position: relative; padding: 14px 15px; margin-bottom: 11px; }
.target { gap: 11px; overflow: hidden; background: linear-gradient(120deg, #fff 45%, #eff9ff); }
.target-text { flex: 1; min-width: 0; }
.author { gap: 7px; font-size: 15px; font-weight: 650; }
.author-name { min-width: 0; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.author :deep(.avatar) { width: 27px; height: 27px; }
.verified-mark { flex: none; gap: 3px; font-size: 11.5px; font-weight: 500; color: #116bb9; }
.verified-mark :deep(.wall-icon) { width: 15px; height: 15px; }
.excerpt { display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; margin-top: 6px; line-height: 1.55; color: #37536c; font-size: 14px; overflow: hidden; overflow-wrap: anywhere; }
.cover { position: relative; flex: none; margin: 0; width: 77px; height: 75px; padding: 0; border-radius: 12px; overflow: hidden; }
.cover image, .evidence image { width: 100%; height: 100%; border-radius: inherit; }
.total { position: absolute; right: 0; bottom: 0; color: white; font-size: 11px; border-radius: 8px 0 0; background: #193752ad; padding: 2px 5px; }
.report-page .reason-card { padding: 0 13px 12px; overflow: hidden; background: linear-gradient(transparent, #fff 77px), linear-gradient(110deg, #f5fbff, #ccecff); }
.clouds { position: absolute; top: 0; left: 0; width: 100%; height: 91px; pointer-events: none; }
.type-head { position: relative; height: 61px; gap: 7px; padding: 4px 4px 0; }
.trail { position: absolute; right: 53px; top: 5px; width: min(30vw, 124px); height: 40px; opacity: .71; }
.guard { position: absolute; right: 0; bottom: 0; width: 86px; height: 61px; }
.sky-mark { font-size: 17px; }
.required { color: #de3b50; font-size: 16px; font-weight: 650; }
.limit { font-size: 12.5px; color: #526f8b; line-height: 1.55; font-variant-numeric: tabular-nums; }
.reason-list { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 5px 4px; }
.reason { display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 6px; position: relative; width: 100%; min-width: 0; min-height: 71px; margin: 0; padding: 3px 0; border-radius: 13px; background: transparent; color: #24415e; font-size: clamp(11px, 3.3vw, 13px); line-height: 19px; font-weight: 500; }
.orb { width: 36px; height: 36px; border-radius: 13px; display: grid; place-items: center; }
.orb :deep(.wall-icon) { width: 21px; height: 21px; }
.reason.picked { color: #0663bd; background: #eaf6ff; box-shadow: inset 0 0 0 1.6px #1387f5; font-weight: 700; }
.picked .orb { background: linear-gradient(136deg, #26acff, #0567d8); box-shadow: 0 3px 7px #007ae33b; }
.picked .orb :deep(.wall-icon) { filter: brightness(0) invert(1); }
.tick { position: absolute; top: 0; right: 0; display: grid; place-items: center; width: 18px; height: 16px; border-radius: 0 12px 0 10px; background: #0477da; }
.tick :deep(.wall-icon) { width: 14px; height: 14px; }
.report-page .description-card { padding-top: 13px; }
.description-box { padding: 10px 12px 7px; border: 1px solid #daebfc; margin: 10px 0 14px; border-radius: 13px; background: #f6faff; }
.description-box:focus-within { border-color: #62adee; }
.description { display: block; width: 100%; height: 53px; font-size: 15px; line-height: 24px; }
.description-box .limit { display: block; text-align: right; }
.amount { color: #066abd; font-weight: 650; }
.label { font-size: 15px; line-height: 1.5; font-weight: 650; }
.evidence-list { margin-top: 9px; gap: 12px; }
.evidence { position: relative; width: min(20vw, 74px); height: min(20vw, 74px); border-radius: 12px; }
.add { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; margin: 0; padding: 0; font-size: 12px; color: #0969b1; font-weight: 550; border: 1px dashed #84beed; background: #eff8ff; }
.plus { display: grid; place-items: center; width: 23px; height: 23px; }
.plus::before, .plus::after { content: ''; grid-area: 1 / 1; width: 18px; height: 2px; background: currentColor; border-radius: 1px; }
.plus::after { transform: rotate(90deg); }
.remove { position: absolute; top: -11px; right: -11px; width: 36px; height: 36px; padding: 0; display: grid; place-items: center; background: transparent; }
.remove text { width: 20px; height: 20px; border-radius: 50%; background: #27425ac9; color: #fff; font-size: 16px; line-height: 19px; box-shadow: 0 0 0 2px #fff; }
.submit-report { margin: 16px 6px 0; width: calc(100% - 12px); }
.submit-report :deep(.wall-icon) { width: 20px; height: 20px; }
@media (max-width: 369px) {
  .report-page .reason-card { padding-inline: 7px; }
  .reason-list { column-gap: 2px; }
  .report-page .target { padding-inline: 12px; }
  .cover { width: 64px; height: 66px; }
  .author { gap: 4px; }
}
@media (max-height: 745px) {
  .reason { min-height: 62px; gap: 3px; }
  .orb { width: 32px; height: 32px; }
  .report-page .report-card { margin-bottom: 9px; }
}
</style>
