<script setup lang="ts">
defineProps<{ title: string }>()
defineEmits<{ close: [] }>()
</script>

<template>
  <view class="sheet-mask" @tap="$emit('close')" @touchmove.stop.prevent>
    <view class="sheet" role="dialog" :aria-label="title" @tap.stop>
      <text class="sheet-title">{{ title }}</text>
      <slot />
    </view>
  </view>
</template>

<style scoped>
.sheet-mask { position: fixed; inset: 0; z-index: 22; display: flex; align-items: flex-end; justify-content: center; background: #0004; }
.sheet { width: 100%; max-width: 520px; max-height: 88vh; overflow: auto; padding: 0 28rpx env(safe-area-inset-bottom); border-radius: 26rpx 26rpx 0 0; background: #fff; }
.sheet-title { display: block; padding: 30rpx 0 34rpx; text-align: center; font-size: 28rpx; font-weight: 750; color: #111; }
</style>
