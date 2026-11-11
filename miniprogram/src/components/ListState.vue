<script setup lang="ts">
defineProps<{ loading: boolean; error?: string; empty: boolean; label: string }>()
defineEmits<{ retry: [] }>()
</script>

<template>
  <view v-if="error || (loading && empty) || empty" class="card state">
    <text class="subtitle">{{ error ? '加载失败' : loading ? '加载中…' : label }}</text>
    <text v-if="error" class="muted">{{ error }}</text>
    <button v-if="error" class="link" @tap="$emit('retry')">重试</button>
  </view>
</template>

<style scoped>
.state { text-align: center; padding: 50rpx 20rpx; }
.state text { display: block; margin-bottom: 8rpx; }
</style>
