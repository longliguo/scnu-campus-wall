<script setup lang="ts">
import WallIcon from './WallIcon.vue'
import WallSheet from './WallSheet.vue'

defineProps<{ title: string; icon: string }>()
defineEmits<{ close: [] }>()
</script>

<template>
  <WallSheet :title="title" @close="$emit('close')">
    <view class="service-panel">
      <WallIcon :name="icon" />
      <view><text class="service-title">{{ title }}</text><text class="service-state">南海华师服务内容待接入</text></view>
    </view>
    <slot />
  </WallSheet>
</template>

<style scoped>
.service-panel { display: flex; align-items: center; gap: 32rpx; min-height: 265rpx; padding: 28rpx 35rpx; margin-bottom: 72rpx; border: 22rpx solid #f5f5f5; background: #fff; }
.service-panel .wall-icon { width: 111rpx; height: 111rpx; }
.service-title, .service-state { display: block; }
.service-title { color: #111; font-weight: 750; font-size: 30rpx; }
.service-state { margin-top: 16rpx; color: #777; font-size: 24rpx; }
</style>
