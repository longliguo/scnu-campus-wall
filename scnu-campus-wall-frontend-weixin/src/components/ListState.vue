<script setup lang="ts">
import { onUnmounted, ref, watch } from 'vue'

const props = defineProps<{ loading: boolean; error?: string; empty: boolean; label: string; loadingLabel?: string; paginated?: boolean }>()
defineEmits<{ retry: [] }>()
const showLoading = ref(false)
let timer: ReturnType<typeof setTimeout> | undefined
watch(() => props.loading, loading => {
  if (timer) clearTimeout(timer)
  showLoading.value = false
  if (loading) timer = setTimeout(() => { showLoading.value = true }, 500)
}, { immediate: true })
onUnmounted(() => { if (timer) clearTimeout(timer) })
</script>

<template>
  <view v-if="paginated && loading && !empty" class="loading-more" role="status">
    <view class="loading-more-spinner" aria-hidden="true" />
    <text>努力加载中…</text>
  </view>
  <view v-else-if="error || (loading && empty && showLoading) || (!loading && empty)" class="card state">
    <view v-if="loading && !error" class="loader" aria-hidden="true"><view class="loader-mark" /></view>
    <text class="subtitle">{{ error ? '加载失败' : loading ? (loadingLabel || '加载中...') : label }}</text>
    <text v-if="error" class="muted">{{ error }}</text>
    <button v-if="error" class="link" @tap="$emit('retry')">重试</button>
  </view>
</template>

<style scoped>
.loading-more { display: flex; align-items: center; justify-content: center; gap: 16rpx; padding: 52rpx 20rpx; color: #aaa; font-size: 26rpx; }
.loading-more-spinner { width: 24rpx; height: 24rpx; border: 3rpx solid #dedede; border-top-color: #999; border-radius: 50%; animation: spin .8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }
.state { text-align: center; padding: 50rpx 20rpx; }
.state text { display: block; margin-bottom: 8rpx; }
.state .subtitle { color: #aaa; font-size: 24rpx; font-weight: 400; }
.loader { width: 56rpx; height: 56rpx; margin: 0 auto 20rpx; position: relative; overflow: hidden; }
.loader::before, .loader::after, .loader-mark { content: ''; position: absolute; width: 19rpx; height: 19rpx; background: var(--wall-primary); animation: pulse 1s ease-in-out infinite alternate; }
.loader::before { left: 3rpx; top: 3rpx; border-radius: 50%; }
.loader::after { right: 3rpx; bottom: 3rpx; clip-path: polygon(100% 0, 100% 100%, 0 100%); animation-delay: .3s; }
.loader-mark { left: 5rpx; bottom: 3rpx; background: var(--wall-soft); clip-path: polygon(50% 0, 100% 100%, 0 100%); animation-delay: .15s; }
@keyframes pulse { from { opacity: .35; } to { opacity: 1; } }
</style>
