<script setup lang="ts">
import type { Category } from '../api/types'
import WallIcon from './WallIcon.vue'
import WallSheet from './WallSheet.vue'

defineProps<{ title: string; categories: Category[]; active?: string; loading?: boolean }>()
defineEmits<{ close: []; select: [category: string] }>()
</script>

<template>
  <WallSheet :title="title" @close="$emit('close')">
    <text v-if="loading" class="muted">分类加载中…</text>
    <view class="category-choices">
      <button v-for="category in categories" :key="category.code" class="category-choice row"
        :class="{ chosen: category.code === active }" @tap="$emit('select', category.code)">
        <WallIcon name="bookmark" /><text>{{ category.label }}</text>
        <text v-if="category.code === active" class="check">✓</text>
      </button>
    </view>
  </WallSheet>
</template>

<style scoped>
.category-choices { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 18rpx 28rpx; padding-bottom: 174rpx; }
.category-choice { min-height: 94rpx; padding: 0 22rpx; gap: 10rpx; border-radius: 6rpx; background: #ededed; text-align: left; color: #484848; font-size: 27rpx; }
.category-choice .wall-icon { width: 24rpx; height: 24rpx; }
.category-choice.chosen { color: #fff; background: var(--wall-primary); }
.chosen .wall-icon { filter: brightness(0) invert(1); }
.check { margin-left: auto; width: 25rpx; height: 25rpx; border-radius: 50%; background: #fff; color: var(--wall-primary); line-height: 25rpx; text-align: center; font-size: 18rpx; }
</style>
