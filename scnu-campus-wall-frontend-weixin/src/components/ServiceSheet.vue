<script setup lang="ts">
import WallIcon from './WallIcon.vue'
import WallSheet from './WallSheet.vue'

defineProps<{ feedback: boolean }>()
defineEmits<{ close: []; write: [] }>()
</script>

<template>
  <WallSheet :title="feedback ? '问题反馈' : '联系作者'" :art="feedback ? 'campus/plane' : 'sheet/stamp'" @close="$emit('close')">
    <view class="service-panel" :class="{ letter: !feedback }">
      <image class="illustration" :src="feedback ? '/static/wall/publish/mascot-write.svg' : '/static/wall/mascot/author.svg'" mode="aspectFit" aria-hidden="true" />
      <view>
        <text class="service-title">{{ feedback ? '遇到什么问题了？' : '南海华师校园墙' }}</text>
        <text class="service-state">{{ feedback ? '写下操作步骤和看到的结果，方便我们排查问题。' : '暂未开放联系作者的渠道。' }}</text>
      </view>
    </view>
    <button v-if="feedback" class="sky-button feedback-link" @tap="$emit('write')"><WallIcon name="edit" />填写反馈</button>
  </WallSheet>
</template>

<style scoped>
.service-panel { position: relative; display: flex; align-items: center; gap: 12px; min-height: 104px; padding: 1px 10px 5px; }
.illustration { flex: none; width: min(28vw, 111px); height: 86px; }
.letter { border-radius: 15px; background: linear-gradient(105deg, #fff6e1, #fff 58%); overflow: hidden; box-shadow: 0 2px 7px #2a568b0c, 0 0 0 1px #dedfdb; }
.letter::after { content: ''; position: absolute; left: 0; right: 0; bottom: 0; height: 5px; background: repeating-linear-gradient(-56deg, #419fe9 0 11px, transparent 11px 20px, #f89481 20px 31px, transparent 31px 40px); opacity: .82; }
.service-title, .service-state { display: block; }
.service-title { font-weight: 700; font-size: 16px; }
.service-state { margin-top: 5px; color: #4a647c; font-size: 14px; line-height: 1.55; }
.feedback-link { margin: 14px 2px 4px; width: calc(100% - 4px); }
.feedback-link :deep(.wall-icon) { width: 19px; height: 19px; }
@media (max-width: 359px) {
  .service-panel { padding: 2px 6px 5px; gap: 7px; }
  .service-state { font-size: 13px; }
}
</style>
