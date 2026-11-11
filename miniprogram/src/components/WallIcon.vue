<script setup lang="ts">
defineProps<{ name: string }>()
</script>

<template>
  <image class="wall-icon" :src="'/static/wall/' + name + '.svg'" mode="aspectFit" aria-hidden="true" />
</template>

<style scoped>
.wall-icon { display: inline-block; flex: none; width: 32rpx; height: 32rpx; vertical-align: middle; }
</style>
