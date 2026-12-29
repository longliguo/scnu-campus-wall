<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue'
import { imageUrl } from '../api/client'
import type { Post } from '../api/types'
import { categoryIcon, relativeTime } from '../ui'
import Avatar from './Avatar.vue'
import WallIcon from './WallIcon.vue'
import AuditImage from './AuditImage.vue'

const props = defineProps<{ post: Post; campus?: boolean; keyword?: string; removable?: boolean; removing?: boolean; showAudit?: boolean }>()
const emit = defineEmits<{ open: [id: string]; remove: [id: string]; audit: [] }>()
const imageStates = ref<Record<string, 'loaded' | 'failed'>>({})
const hovered = shallowRef(false)
const scrolling = shallowRef(false)
const previewLimit = 105
const searchPreview = computed(() => {
  if (!props.keyword) return
  // 按字面量匹配，捕获组保留原文大小写，奇数位是命中的片段。
  const literal = props.keyword.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const pattern = new RegExp('(' + literal + ')', 'i')
  const { content } = props.post
  const first = content.search(pattern)
  if (first < 0) return

  // 四行预览里优先露出首次命中。长前文只留约一行，按字符截取避免拆开 emoji。
  const prefix = Array.from(content.slice(0, first).replace(/[\r\n]+/g, ' '))
  const shortened = prefix.length > 40
  const before = shortened ? '…' + prefix.slice(-16).join('') : prefix.join('')
  const excerpt = Array.from(before + content.slice(first))
  const text = excerpt.length > previewLimit ? excerpt.slice(0, previewLimit).join('') + '…' : excerpt.join('')
  return { parts: text.split(pattern), shortened }
})
const auditLabels = { WAITING: '待审核', PROCESSING: '审核中', PENDING: '待人工审核', APPROVED: '审核已通过', REJECTED: '审核未通过，查看原因', ERROR: '审核异常，查看原因' }

function open(id: string) {
  hovered.value = false
  emit('open', id)
}
</script>

<template>
  <!-- #ifdef H5 -->
  <!-- 原生容器保留 pointerType，命中区域也不会跟随卡片上浮。 -->
  <div @pointerenter="hovered = !!campus && $event.pointerType === 'mouse'" @pointerleave="hovered = false" @pointercancel="hovered = false">
  <!-- #endif -->
  <view class="post-card" :class="{ 'campus-card': campus, pinned: campus && post.pinned, hovered }"
    :hover-class="scrolling ? 'post-scrolling' : 'post-pressed'" :hover-start-time="campus ? 0 : 50" :hover-stay-time="100"
    @touchstart="scrolling = false" @touchmove="scrolling = !!campus" @tap="open(post.id)">
    <view v-if="campus" class="post-sky" aria-hidden="true">
      <image class="cloud" src="/static/wall/campus/cloud.svg" />
      <view class="flight">
        <image class="trail" :src="post.pinned ? '/static/wall/campus/flight-pinned.svg' : '/static/wall/campus/flight.svg'" mode="scaleToFill" />
        <image class="goal" src="/static/wall/campus/spark.svg" />
        <view class="glider"><image class="plane" src="/static/wall/campus/plane.svg" /></view>
      </view>
    </view>
    <view class="row post-header">
      <Avatar :name="post.author" :path="post.avatar" />
      <image v-if="campus" class="avatar-star" src="/static/wall/campus/spark.svg" aria-hidden="true" />
      <view class="post-byline">
        <view class="author-line">
          <text class="post-author">{{ post.author }}</text>
          <view v-if="post.authorVerified" class="verified-mark row"><WallIcon :name="campus ? 'campus/verified' : 'verify'" />校园认证</view>
        </view>
        <view v-if="campus" class="post-meta row" :aria-label="relativeTime(post.createdAt) + '，' + post.views + ' 次围观'">
          <text>{{ relativeTime(post.createdAt) }}</text>
          <WallIcon name="campus/eye" />
          <text>{{ post.views }}</text><text>次围观</text>
        </view>
        <text v-else class="post-meta">{{ relativeTime(post.createdAt) }} · {{ post.views }} 次围观</text>
      </view>
      <button v-if="removable" class="post-remove row" :disabled="removing" @tap.stop="$emit('remove', post.id)">
        <WallIcon name="trash-active" />删除
      </button>
      <view v-else-if="post.pinned" class="post-pin"><WallIcon v-if="campus" name="campus/pin" />置顶中</view>
    </view>
    <text v-if="searchPreview" class="body-copy post-preview"><text v-for="(part, index) in searchPreview.parts" :key="index"
      :class="{ highlight: index % 2 === 1 }">{{ part }}</text></text>
    <text v-else class="body-copy post-preview">{{ post.content }}</text>
    <text v-if="post.content.length > previewLimit || searchPreview?.shortened" class="expand">展开全文</text>
    <view v-if="post.images.length" class="grid" :class="{ single: post.images.length === 1, paired: post.images.length === 2 || post.images.length === 4 }">
      <template v-if="post.auditStatus && post.auditStatus !== 'APPROVED'">
        <AuditImage v-for="(path, index) in post.images" :key="path + index" :path="path" />
      </template>
      <template v-else-if="campus">
        <view v-for="(path, index) in post.images" :key="path + index" class="campus-photo">
          <image :src="imageUrl(path)" mode="aspectFill" lazy-load :aria-label="'帖子配图 ' + (index + 1)"
            @load="imageStates[path] = 'loaded'" @error="imageStates[path] = 'failed'" />
          <text v-if="imageStates[path] !== 'loaded'" class="photo-state">{{ imageStates[path] === 'failed' ? '图片加载失败' : '图片加载中…' }}</text>
        </view>
      </template>
      <template v-else>
        <image v-for="(path, index) in post.images" :key="path + index" :src="imageUrl(path)" mode="aspectFill" lazy-load :aria-label="'帖子配图 ' + (index + 1)" />
      </template>
    </view>
    <view class="row metadata">
      <button v-if="showAudit && post.auditStatus" class="audit-status" :aria-label="auditLabels[post.auditStatus]" @tap.stop="$emit('audit')">
        <WallIcon :name="post.auditStatus === 'APPROVED' ? 'audit-approved' : ['WAITING', 'PROCESSING', 'PENDING'].includes(post.auditStatus) ? 'audit-pending' : 'audit-rejected'" />
      </button>
      <view v-if="campus" class="wall-tag row" :class="'tag-' + post.category">
        <WallIcon :name="categoryIcon(post.category)" /><text>{{ post.categoryLabel }}</text>
      </view>
      <text v-else class="wall-tag"># {{ post.categoryLabel }}</text>
      <view class="row counts">
        <view class="row" :aria-label="post.comments + ' 条评论'"><WallIcon :name="campus ? 'campus/chat' : 'bubble'" /><text>{{ post.comments }}</text></view>
        <view class="row" :class="{ liked: post.liked }" :aria-label="post.likes + ' 次点赞'"><WallIcon :name="post.liked ? 'like-active' : 'like'" /><text>{{ post.likes }}</text></view>
      </view>
    </view>
  </view>
  <!-- #ifdef H5 -->
  </div>
  <!-- #endif -->
</template>

<style scoped>
.post-card { background: #fff; border-radius: 15px; padding: 14px 15px 12px; margin-bottom: 10px; box-shadow: 0 2px 8px #163b6509; }
.post-pressed { background: #f9fbfd; }
.post-header { gap: 10px; }
.post-header :deep(.avatar) { width: 38px; height: 38px; }
.post-byline { min-width: 0; flex: 1; }
.author-line { display: flex; align-items: center; gap: 5px; }
.post-author { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #1e3048; font-size: clamp(14px, 28rpx, 16px); line-height: 1.45; font-weight: 650; }
.verified-mark { flex: none; gap: 2px; color: var(--wall-primary); font-size: 11px; }
.verified-mark :deep(.wall-icon) { width: 14px; height: 14px; }
.post-meta { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--wall-muted); font-size: clamp(12px, 23rpx, 13px); line-height: 1.5; }
.post-pin { flex: none; color: var(--wall-primary); font-size: 12px; font-weight: 600; padding: 3px 7px; border-radius: 6px; background: var(--wall-soft); }
.post-remove { position: relative; z-index: 0; flex: none; margin: 0 0 0 auto; min-height: 44px; padding: 0 9px; font-size: 13px; gap: 3px; color: #a53f45; background: transparent; }
.post-remove::before { content: ''; position: absolute; z-index: -1; inset: 7px 1px; border-radius: 18px; background: #fff; box-shadow: 0 0 0 1px #f3d9da; }
.campus-card .audit-status :deep(.wall-icon) { width: 22px; height: 22px; }
.post-remove :deep(.wall-icon) { width: 15px; height: 15px; }
.post-preview { display: -webkit-box; margin-top: 10px; color: #1e2430; font-size: clamp(15px, 30rpx, 18px); line-height: 1.6; -webkit-line-clamp: 4; -webkit-box-orient: vertical; overflow: hidden; }
.expand { display: block; color: var(--wall-primary); font-size: 14px; margin-top: 3px; }
.grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 5px; margin-top: 10px; }
.grid.single { grid-template-columns: 1fr; }
.grid.paired { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.grid image, .grid :deep(.audit-image) { width: 100%; height: auto; aspect-ratio: 1; border-radius: 8px; background: var(--wall-background); }
.grid.single image, .grid.single :deep(.audit-image) { aspect-ratio: 16 / 9; }
.metadata { margin-top: 12px; gap: 8px; }
.metadata > .wall-tag { min-width: 0; overflow: hidden; text-overflow: ellipsis; padding: 3px 7px; font-size: clamp(12px, 24rpx, 14px); border-radius: 6px; }
.counts { flex: none; margin-left: auto; gap: 16px; color: var(--wall-muted); font-size: clamp(13px, 25rpx, 15px); }
.counts .row { gap: 4px; }
.metadata :deep(.wall-icon) { width: 17px; height: 17px; }
.liked { color: var(--wall-primary); }
.audit-status { flex: none; width: 44px; height: 44px; margin: -10px -6px -10px -12px; padding: 0; background: transparent; display: flex; align-items: center; justify-content: center; }

.campus-card {
  position: relative; cursor: pointer; padding: 13px 14px 11px; margin-bottom: 12px; border-radius: 18px;
  background: radial-gradient(ellipse 78% 75px at 95% 0, #bde7ff, transparent 98%), linear-gradient(182deg, #f1faff, #fff 76px);
  box-shadow: 0 2px 6px #285e9312, 0 0 0 1px #c8e2f7;
  transition: transform .23s cubic-bezier(.2,.8,.22,1), box-shadow .25s;
}
.campus-card.pinned {
  background: radial-gradient(ellipse 79% 84px at 96% 0, #a6ddff, transparent), linear-gradient(165deg, #e8f7ff, #fff 57%);
  box-shadow: 0 2px 6px #285e9312, 0 0 0 1px #8ccdfb;
}
.campus-card .post-header { position: relative; height: 40px; gap: 11px; }
.campus-card :deep(.avatar) { width: 40px; height: 40px; box-sizing: border-box; border: 2px solid #fff; box-shadow: 0 0 0 1.3px #7ac6ff; }
.avatar-star { position: absolute; left: 28px; bottom: 0; width: 16px; height: 16px; transform: rotate(12deg); pointer-events: none; }
.campus-card .post-byline { max-width: 143px; }
.campus-card .author-line { gap: 6px; }
.campus-card .post-author { color: #172f4c; font-size: 15px; font-weight: 700; line-height: 21px; }
.campus-card .verified-mark { white-space: nowrap; font-weight: 500; }
/* 一行放不下时，只收起“次围观”三个字，保留日期、眼睛图标和数字。 */
.campus-card .post-meta { display: flex; flex-wrap: wrap; align-content: flex-start; height: 16px; margin-top: 2px; gap: 2px; font-size: 11.5px; line-height: 16px; color: #536d8a; font-variant-numeric: tabular-nums; }
.campus-card .post-meta text { white-space: nowrap; }
.campus-card .post-header :deep(.wall-icon) { width: 15px; height: 15px; }
.campus-card .post-pin {
  position: absolute; top: -13px; right: 0; display: flex; align-items: center; gap: 2px; height: 29px;
  padding: 0 9px 3px 7px; background: linear-gradient(135deg, #ffedb1, #ffce88); color: #9f420e;
  border-radius: 0 0 10px 10px; box-shadow: 0 2px 0 #e89a493b; white-space: nowrap;
}
.campus-card .post-pin::after { content: ''; position: absolute; left: 8px; right: 8px; bottom: 3px; border-bottom: 1px dashed #9f420e54; }
.campus-card .post-preview { margin-top: 9px; font-size: clamp(15px, 4vw, 16px); line-height: 1.56; letter-spacing: .08px; color: #172f4c; overflow-wrap: anywhere; }
.campus-card .expand { font-size: 13px; font-weight: 500; }
.highlight { font-weight: 700; color: #006ecb; background: linear-gradient(transparent 65%, #ffe99c 65%, #ffe99c 92%, transparent 92%); }
.campus-photo { position: relative; aspect-ratio: 1; overflow: hidden; border-radius: 9px; }
.single .campus-photo { aspect-ratio: 16 / 9; border-radius: 11px; }
.campus-photo image, .photo-state { position: absolute; inset: 0; width: 100%; height: 100%; }
.campus-photo image { transition: transform .42s cubic-bezier(.24,.72,.24,1); }
.photo-state { display: flex; justify-content: center; align-items: center; font-size: 12px; color: #637791; background: #eaf4fc; }
.campus-card .metadata { margin-top: 10px; padding-top: 8px; border-top: 1px solid #e1edf7; }
.campus-card .wall-tag { display: flex; gap: 5px; height: 25px; padding: 0 9px 0 7px; border-radius: 9px 9px 9px 3px; background: #e7f5ff; color: #086abf; font-size: 12px; font-weight: 600; }
.campus-card .wall-tag text { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.campus-card .wall-tag :deep(.wall-icon) { width: 16px; height: 16px; }
.campus-card .tag-used { color: #a45815; background: #fff1e3; }
.campus-card .tag-help { color: #5563bc; background: #eff0fb; }
.campus-card .tag-talk { color: #bb4a31; background: #fff0ec; }
.campus-card .tag-social { color: #b5366a; background: #fceef5; }
.campus-card .tag-group { color: #167967; background: #eaf6f3; }
.campus-card .tag-feature { color: #9052ab; background: #f7effc; }
.campus-card .counts { gap: 18px; color: #536d8a; font-size: 13px; font-weight: 500; font-variant-numeric: tabular-nums; }
.campus-card .counts :deep(.wall-icon) { width: 18px; height: 18px; }
.campus-card .liked { font-weight: 600; }

.post-sky { position: absolute; top: 0; right: 0; left: 200px; height: 66px; border-top-right-radius: inherit; overflow: hidden; pointer-events: none; mask-image: linear-gradient(90deg, transparent, #000 14px); }
.cloud { position: absolute; right: -5px; bottom: 1px; width: 174px; height: 60px; transition: transform .72s ease-out; }
/* 飞机与虚线共用起终点，平移一条航线的宽度即可适配不同屏宽。 */
.flight { position: absolute; inset: 0 23px 0 25px; }
.trail { width: 100%; height: 100%; opacity: .58; transition: opacity .36s; }
.goal { position: absolute; right: -8px; top: 15px; width: 16px; height: 16px; transition: opacity .16s, transform .3s; }
.glider { position: absolute; top: 41px; width: 100%; transition: transform .4s ease-in-out; }
.plane { position: absolute; left: -17.5px; top: -15px; width: 35px; height: 30px; transform: rotate(-17deg); }
.pinned .goal { top: 39px; width: 14px; height: 14px; }
.pinned .glider { top: 39px; }
.pinned .plane { width: 26px; height: 22px; left: -13px; top: -11px; transform: rotate(25deg); }
.campus-card.hovered { transform: translateY(-4px); box-shadow: 0 8px 18px #247dcc38, 0 0 0 1.5px #53b0fb; }
.campus-card.post-pressed { transform: scale(.983); transition-duration: .095s; box-shadow: 0 1px 3px #285e9312, 0 0 0 1.6px #53b0fb; }
.hovered .glider, .post-pressed .glider { transform: translate(100%, -18px); transition: transform .86s cubic-bezier(.23,.05,.22,1); }
.pinned.hovered .glider, .pinned.post-pressed .glider { transform: translate(100%, 7.5px); }
.hovered .plane, .post-pressed .plane { animation: glide .86s linear; }
.pinned.hovered .plane, .pinned.post-pressed .plane { animation: glide-pinned .86s ease-out forwards; }
.hovered .goal, .post-pressed .goal { opacity: 0; transform: scale(1.6) rotate(58deg); transition-delay: .38s; }
.hovered .cloud, .post-pressed .cloud { transform: translateX(-9px); }
.hovered .trail, .post-pressed .trail { opacity: .85; }
.hovered .avatar-star, .post-pressed .avatar-star { animation: twinkle .52s ease-out; }
.hovered .campus-photo image, .post-pressed .campus-photo image { transform: scale(1.035); }
@keyframes glide {
  0%, 100% { transform: rotate(-17deg); }
  15% { transform: translateY(-8px) rotate(16deg); }
  28% { transform: translateY(1px) rotate(40deg); }
  45% { transform: translateY(10px) rotate(21deg); }
  60% { transform: translateY(8px) rotate(-1deg); }
  80% { transform: translateY(2px) rotate(-16deg); }
}
@keyframes glide-pinned {
  0% { transform: rotate(25deg); }
  33% { transform: translateY(5px) rotate(15deg); }
  100% { transform: rotate(8deg); }
}
@keyframes twinkle {
  0%, 100% { transform: rotate(12deg); }
  48% { transform: rotate(78deg) scale(1.5); }
}
@media (max-width: 353px) {
  .campus-card .post-preview { letter-spacing: -.35px; text-wrap: balance; }
}
@media (max-width: 344px) {
  .campus-card { padding-left: 11px; padding-right: 11px; }
  .campus-card .post-header { gap: 9px; }
  .campus-card :deep(.avatar) { width: 36px; height: 36px; }
  .avatar-star { left: 24px; }
  .campus-card .author-line { gap: 4px; }
  .campus-card .post-author { font-size: 14px; }
  .campus-card .post-meta { font-size: 11px; }
  .campus-card .counts { gap: 13px; }
  .post-sky { left: 193px; }
}
@media (prefers-reduced-motion: reduce) {
  .campus-card, .campus-card.hovered, .campus-card.post-pressed,
  .campus-card .flight .glider, .campus-card .cloud, .campus-card .goal, .campus-card .campus-photo image {
    transition: none; transform: none; opacity: 1;
  }
  .campus-card .trail { transition: none; }
  .campus-card .flight .plane, .campus-card .avatar-star { animation: none; }
}
</style>
