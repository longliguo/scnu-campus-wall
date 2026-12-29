<script setup lang="ts">
defineProps<{ label: string; scene?: 'like' | 'chat' | 'mine' | 'room' | 'fave' }>()
</script>

<template>
  <view class="wall-empty">
    <image class="empty-image" :src="scene ? '/static/wall/mascot/' + scene + '-empty.svg' : '/static/wall/empty.svg'" mode="aspectFit" aria-hidden="true" />
    <text>{{ label }}</text>
  </view>
</template>

<style scoped>
.wall-empty { display: flex; flex-direction: column; align-items: center; gap: 14px; color: #536e8a; font-size: 14px; line-height: 1.6; text-align: center; }
.empty-image { width: min(51vw, 196px); height: min(42vw, 161px); }
</style>
