<script setup lang="ts">
import { shallowRef } from 'vue'
import WallIcon from '../../components/WallIcon.vue'

const props = defineProps<{ words: string[] }>()
const emit = defineEmits<{ select: [word: string]; change: [words: string[]] }>()
const managing = shallowRef(false)

function select(word: string) {
  if (managing.value) emit('change', props.words.filter(item => item !== word))
  else emit('select', word)
}
</script>

<template>
  <view class="history">
    <view class="row history-heading">
      <WallIcon name="discover/history" /><text>搜索历史</text>
      <template v-if="managing">
        <button class="clear" @tap="$emit('change', [])">清空</button>
        <button class="done" @tap="managing = false">完成</button>
      </template>
      <button v-else class="manage row" @tap="managing = true"><WallIcon name="discover/edit" />管理</button>
    </view>
    <view class="words">
      <button v-for="word in words" :key="word" class="word" :aria-label="managing ? '删除搜索记录 ' + word : word" @tap="select(word)">
        <view class="word-label"><text class="keyword">{{ word }}</text><text v-if="managing" class="remove-word">×</text></view>
      </button>
    </view>
  </view>
</template>

<style scoped>
.history { padding: 0 15px 5px; margin-bottom: 12px; background: #fff; border-radius: 18px; box-shadow: 0 2px 6px #285e9312, 0 0 0 1px #cce3f6; }
.history-heading { height: 44px; gap: 6px; color: #172f4b; font-size: 16px; font-weight: 700; }
.history-heading :deep(.wall-icon) { width: 20px; height: 20px; }
.manage, .clear, .done { min-width: 44px; height: 44px; margin: 0; padding: 0; background: transparent; font-size: 13px; line-height: 44px; font-weight: 400; }
.manage { margin-left: auto; color: #536e89; gap: 4px; }
.manage :deep(.wall-icon) { width: 16px; height: 16px; }
.clear { margin-left: auto; color: #b44337; }
.done { position: relative; color: var(--wall-primary); font-weight: 700; }
.done::before { content: ''; position: absolute; left: -3px; top: 14px; width: 1px; height: 16px; background: #d8e8f9; }
.words { display: flex; flex-wrap: wrap; column-gap: 8px; margin-top: -6px; }
.word { display: flex; align-items: center; max-width: 100%; height: 44px; margin: 0; padding: 0; background: transparent; border-radius: 16px; }
.word-label { display: flex; align-items: center; gap: 5px; padding: 0 11px; min-width: 0; height: 30px; color: #274867; background: #edf6ff; font-size: 14px; border-radius: 16px; }
.keyword { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.remove-word { flex: none; color: #536d8a; font-size: 17px; line-height: 1; }
@media (max-width: 386px) {
  .history { padding-inline: 13px; }
  .words { column-gap: 6px; }
  .word-label { padding: 0 9px; font-size: 13.5px; }
}
@media (max-width: 355px) {
  .word-label { padding: 0 7px; font-size: 13px; }
}
</style>
