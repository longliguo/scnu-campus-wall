<script setup lang="ts">
defineProps<{ label: string }>()
</script>

<template>
  <view class="wall-empty">
    <image class="empty-image" src="/static/wall/empty.svg" mode="aspectFit" aria-hidden="true" />
    <text>{{ label }}</text>
  </view>
</template>

<style scoped>
.wall-empty { display: flex; flex-direction: column; align-items: center; gap: 28rpx; color: #888; font-size: 24rpx; text-align: center; }
.empty-image { width: 210rpx; height: 210rpx; }
</style>
