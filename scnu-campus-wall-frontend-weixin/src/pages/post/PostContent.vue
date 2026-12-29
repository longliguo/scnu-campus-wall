<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue'
import { imageUrl } from '../../api/client'
import type { Post } from '../../api/types'
import { categoryIcon, relativeTime } from '../../ui'
import Avatar from '../../components/Avatar.vue'
import WallIcon from '../../components/WallIcon.vue'

const props = defineProps<{ post: Post; busy: boolean }>()
defineEmits<{ message: []; report: [] }>()
const images = computed(() => props.post.images.map(imageUrl))
const current = shallowRef(0)
const imageStates = ref<Record<string, 'loaded' | 'failed'>>({})

function preview(index: number) {
  uni.previewImage({ urls: images.value, current: images.value[index] })
}

function copyContact() {
  uni.setClipboardData({ data: props.post.contactAccount })
}
</script>

<template>
  <view class="post-section">
    <view v-if="images.length" class="poster">
      <swiper class="gallery" :indicator-dots="false" @change="current = $event.detail.current">
        <swiper-item v-for="(url, index) in images" :key="url + index" @tap="preview(index)">
          <image class="cover" mode="aspectFill" :src="url" :aria-label="'查看帖子配图 ' + (index + 1)"
            @load="imageStates[url] = 'loaded'" @error="imageStates[url] = 'failed'" />
          <text v-if="imageStates[url] !== 'loaded'" class="photo-state">
            {{ imageStates[url] === 'failed' ? '图片加载失败' : '图片加载中…' }}
          </text>
        </swiper-item>
      </swiper>
      <text v-if="images.length > 1" class="photo-count">{{ current + 1 }} / {{ images.length }}</text>
    </view>
    <view class="post-body" :class="{ raised: images.length }">
      <view class="author-row row">
        <view class="portrait">
          <Avatar :name="post.author" :path="post.avatar" />
          <image class="spark" src="/static/wall/campus/spark.svg" aria-hidden="true" />
        </view>
        <view class="author">
          <view class="byline row">
            <text class="author-name">{{ post.author }}</text>
            <view v-if="post.authorVerified" class="verified-mark row"><WallIcon name="campus/verified" />校园认证</view>
          </view>
          <view class="post-meta row">
            <text>{{ relativeTime(post.createdAt) }}</text>
            <view class="views row"><WallIcon name="campus/eye" /><text>{{ post.views }} 次围观</text></view>
          </view>
        </view>
        <view v-if="post.pinned" class="post-pin row"><WallIcon name="campus/pin" />置顶中</view>
        <button v-else class="message" @tap="$emit('message')">
          <view class="message-label row"><WallIcon name="post/message" />私信</view>
        </button>
      </view>
      <text v-if="post.content" class="body-copy post-content">{{ post.content }}</text>
      <view class="post-footer row" :class="{ pinned: post.pinned }">
        <view class="category row"><WallIcon :name="categoryIcon(post.category)" /><text>{{ post.categoryLabel }}</text></view>
        <button v-if="post.pinned" class="row" @tap="$emit('message')"><WallIcon name="post/message" />私信</button>
        <button class="row" :disabled="busy" @tap="$emit('report')"><WallIcon name="post/report" />举报</button>
      </view>
      <view v-if="post.contactAccount" class="contact row between">
        <text class="contact-text">联系方式：{{ post.contactType === 'qq' ? 'QQ' : '微信' }} {{ post.contactAccount }}</text>
        <button class="link" @tap="copyContact">一键复制</button>
      </view>
    </view>
  </view>
</template>

<style scoped>
.poster { position: relative; height: min(69.5vw, 362px, 58vh); min-height: 184px; background: linear-gradient(155deg, #6a8bb5, #c0dafa); }
.gallery, .cover { width: 100%; height: 100%; }
.cover { transition: transform .45s cubic-bezier(.2,.75,.25,1); }
.photo-state { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; font-size: 13px; background: linear-gradient(#7898bf, #e4f2ff 65%); color: #315474; }
.photo-count { position: absolute; bottom: 32px; right: 16px; background: #122e4eb8; border-radius: 15px; padding: 3px 10px; color: #fff; font-size: 12px; pointer-events: none; }
.post-body { position: relative; background: #fff; padding: 0 var(--detail-gutter); }
.post-body.raised { margin-top: -19px; border-radius: 24px 24px 0 0; }
.author-row { position: relative; gap: 11px; padding-top: 13px; }
.portrait { position: relative; flex: none; width: 42px; height: 42px; }
.portrait :deep(.avatar) { width: 42px; height: 42px; border-radius: 50%; box-sizing: border-box; border: 2px solid #fff; box-shadow: 0 0 0 1.4px #70bdff; }
.spark { position: absolute; bottom: 0; right: -5px; width: 16px; height: 16px; }
.author { min-width: 0; flex: 1; }
.byline { gap: 6px; }
.author-name { font-size: 16px; font-weight: 700; line-height: 23px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.verified-mark { flex: none; gap: 2px; font-size: 11px; font-weight: 500; color: var(--wall-primary); }
.author :deep(.wall-icon) { width: 15px; height: 15px; }
.post-meta { gap: 3px 9px; flex-wrap: wrap; margin-top: 3px; font-size: 12px; line-height: 17px; color: #526e8d; white-space: nowrap; font-variant-numeric: tabular-nums; }
.views { gap: 3px; }
.post-pin { align-self: flex-start; flex: none; gap: 3px; position: relative; margin-top: -13px; height: 30px; padding: 0 9px 3px 7px; border-radius: 0 0 11px 11px; background: linear-gradient(120deg, #ffefaf, #ffd08e); color: #9a4116; font-size: 12px; font-weight: 700; }
.post-pin::after { content: ''; position: absolute; left: 7px; bottom: 3px; right: 7px; border-bottom: 1px dashed #c7774166; }
.post-pin :deep(.wall-icon) { width: 14px; height: 14px; }
.message { flex: none; display: flex; align-items: center; min-height: 44px; padding: 0; background: transparent; border-radius: 22px; }
.message-label { min-height: 32px; padding: 0 10px; gap: 5px; font-size: 13px; line-height: 1.4; font-weight: 600; border-radius: 18px; background: #e7f5ff; color: var(--wall-primary); border: 1px solid #c3e0f9; }
.message-label :deep(.wall-icon), .category :deep(.wall-icon) { width: 16px; height: 16px; }
.post-content { display: block; margin-top: 12px; color: #1b3551; font-size: clamp(15px, 4.15vw, 16px); line-height: 1.62; overflow-wrap: anywhere; }
.post-footer { min-height: 50px; gap: 17px; }
.post-footer.pinned { border-top: 1px solid #e8f0f8; margin-top: 12px; }
.category { gap: 4px; min-width: 0; height: 26px; padding: 0 8px; margin-right: auto; border-radius: 7px; background: #e7f5ff; color: var(--wall-primary); font-size: 12px; font-weight: 600; }
.category text { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.post-footer button { min-height: 44px; flex: none; gap: 4px; margin: 0; background: transparent; padding: 0; color: var(--wall-muted); font-size: 13px; }
.post-footer button :deep(.wall-icon) { width: 17px; height: 17px; }
.contact { border-top: 1px solid #e8f0f8; color: #526e8d; font-size: 13px; }
.contact-text { min-width: 0; overflow-wrap: anywhere; }
.contact .link { flex: none; min-height: 44px; padding: 0; margin: 0; font-size: 13px; }
@media (max-width: 365px) {
  .author-row { gap: 8px; }
  .author-name { font-size: 15px; }
  .byline { gap: 4px; }
  .post-meta { gap: 2px 6px; font-size: 11px; }
}
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .cover:hover { transform: scale(1.025); }
}
</style>
