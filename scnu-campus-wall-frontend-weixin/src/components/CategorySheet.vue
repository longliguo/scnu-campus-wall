<script setup lang="ts">
import type { Category } from '../api/types'
import WallIcon from './WallIcon.vue'
import WallSheet from './WallSheet.vue'

defineProps<{ title: string; categories: Category[]; active?: string; loading?: boolean }>()
defineEmits<{ close: []; select: [category: string] }>()
const illustrated = ['used', 'help', 'life', 'talk', 'social', 'group']
</script>

<template>
  <WallSheet :title="title" art="publish/mascot-fly" @close="$emit('close')">
    <text v-if="loading || !categories.length" class="empty" role="status">{{ loading ? '分类加载中…' : '暂无可发布的分类' }}</text>
    <view v-else class="category-choices">
      <button v-for="category in categories" :key="category.code" class="category-choice"
        :class="['tile-' + category.code, { chosen: category.code === active }]"
        :aria-pressed="category.code === active" @tap="$emit('select', category.code)">
        <WallIcon :name="illustrated.includes(category.code) ? 'sheet/' + category.code : 'tag'" />
        <text>{{ category.label }}</text>
        <image v-if="category.code === active" class="check" src="/static/wall/sheet/check.svg" aria-hidden="true" />
      </button>
    </view>
  </WallSheet>
</template>

<style scoped>
.empty { display: block; padding: 24px 0; text-align: center; color: #526f8b; font-size: 14px; }
.category-choices { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; }
.category-choice {
  position: relative; display: flex; flex-direction: column; justify-content: center; align-items: center; gap: 4px;
  width: 100%; min-width: 0; min-height: 83px; padding: 5px 3px; border-radius: 17px; border: 1px solid #c8e5fb;
  background: linear-gradient(144deg, #ffffff70, transparent 80%), #e4f4ff; color: #1d3a57;
  font-size: 14px; font-weight: 650; line-height: 1.4; overflow-wrap: anywhere;
}
.category-choice::before { content: ''; position: absolute; right: 0; top: 0; width: 48%; height: 46%; background: radial-gradient(white 1px, transparent 1.3px) 0 0 / 6px 6px; mask-image: linear-gradient(210deg, black 20%, transparent 72%); }
.category-choice :deep(.wall-icon) { width: 46px; height: 46px; filter: drop-shadow(0 2px 0 white) drop-shadow(0 2px 2px #0f477515); }
.tile-used { background-color: #fff3dd; border-color: #f8dfab; }
.tile-help { background-color: #f0eeff; border-color: #e0dbff; }
.tile-talk { background-color: #fff0e9; border-color: #ffdbce; }
.tile-social { background-color: #ffeef4; border-color: #ffd8e6; }
.tile-group { background-color: #e4f8f3; border-color: #c4ecdf; }
.chosen { color: #005ca8; border-color: #0782e6; box-shadow: inset 0 0 0 1px #0782e6; }
.check { position: absolute; top: 5px; right: 5px; width: 19px; height: 19px; padding: 2px; border-radius: 50%; background: #0576d7; }
@media (max-width: 359px) {
  .category-choices { gap: 7px; }
  .category-choice { font-size: 13px; }
}
</style>
