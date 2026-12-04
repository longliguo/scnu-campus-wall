<script setup lang="ts">
import { shallowRef, watch } from 'vue'
import { downloadAuditImage } from '../api/client'
const props = defineProps<{ path: string }>()
const source = shallowRef('')
const failed = shallowRef(false)
watch(() => props.path, async (path, _previous, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  source.value = ''; failed.value = false
  try { const result = await downloadAuditImage(path); if (active) source.value = result }
  catch { if (active) failed.value = true }
}, { immediate: true })
</script>
<template>
  <image v-if="source" :src="source" mode="aspectFit" class="audit-image" />
  <text v-else>{{ failed ? '图片加载失败' : '图片加载中…' }}</text>
</template>
<style scoped>
.audit-image { width: 180rpx; height: 180rpx; }
</style>
