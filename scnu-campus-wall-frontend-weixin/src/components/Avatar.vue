<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { imageUrl } from '../api/client'
import { defaultAvatar } from '../api/avatars'

const props = defineProps<{ name: string; path?: string; local?: string }>()
const failed = shallowRef('')
const requested = computed(() => props.local || (props.path ? imageUrl(props.path) : ''))
const source = computed(() => requested.value && requested.value !== failed.value ? requested.value : defaultAvatar)
</script>

<template>
  <image class="avatar" :src="source" mode="aspectFill" :aria-label="name + '的头像'" @error="failed = requested" />
</template>

<style scoped>
.avatar { display: block; flex: none; width: 68rpx; height: 68rpx; border-radius: 50%; }
</style>
