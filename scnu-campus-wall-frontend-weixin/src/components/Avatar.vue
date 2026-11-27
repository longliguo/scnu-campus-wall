<script setup lang="ts">
import { imageUrl } from '../api/client'
defineProps<{ name: string; path?: string }>()
</script>

<template>
  <image v-if="path" class="avatar" :src="imageUrl(path)" mode="aspectFill" />
  <image v-else class="avatar" src="/static/wall/avatar.svg" mode="aspectFit" :aria-label="name" />
</template>

<style scoped>
.avatar { flex: none; width: 68rpx; height: 68rpx; border-radius: 50%; }
</style>
