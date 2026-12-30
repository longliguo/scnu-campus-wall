<script setup lang="ts">
import type { CategoryItem } from '../api'
import WallIcon from './WallIcon.vue'
import tag from '../assets/category/tag.svg'

defineProps<{ publishable: CategoryItem[]; browseOnly: CategoryItem[] }>()
const icons = import.meta.glob<string>('../assets/category/{used,help,life,talk,social,group}.svg', { eager: true, import: 'default' })
</script>

<template>
  <section class="category-preview" aria-label="微信端预览">
    <div class="preview-title"><h2><WallIcon name="phone" />微信端预览</h2><span>发布面板</span></div>
    <div class="sheet">
      <div class="sheet-title">
        <h3>选择帖子分类</h3>
        <img src="../assets/category/mascot-fly.svg" alt="" />
      </div>
      <div v-if="publishable.length" class="choices">
        <div v-for="item in publishable" :key="item.id" class="choice" :data-code="item.code">
          <img :src="icons['../assets/category/' + item.code + '.svg'] || tag" alt="" />
          {{ item.label }}
        </div>
      </div>
      <p v-else>暂无可发布的分类</p>
    </div>
    <div v-if="browseOnly.length" class="note">
      <h3><WallIcon name="eye" />仅浏览的分类</h3>
      <p>{{ browseOnly.map(item => '「' + item.label + '」').join('、') }}在分类栏可见，发布时隐藏。</p>
    </div>
  </section>
</template>

<style scoped>
.category-preview {
  display: flex; flex-direction: column; align-items: center; justify-content: space-between; gap: 28px;
  min-width: 0; padding: 22px clamp(14px, 1.6vw, 28px); background: #f8fafb; border-left: 1px solid var(--hairline);
}
.preview-title { width: 100%; display: flex; align-items: center; justify-content: space-between; color: #49627b; font-size: 14px; }
h2 { color: #1d3044; }
.sheet {
  position: relative; isolation: isolate; overflow: hidden; width: 100%; max-width: 405px; padding: 12px;
  background: white; border: 7px solid white; border-radius: 26px; box-shadow: 0 5px 20px #1e405811, 0 0 0 1px #dfe8f0;
}
.sheet::before {
  content: ''; position: absolute; inset: 0 0 auto; height: 120px; z-index: -1; pointer-events: none;
  background: url('../assets/category/clouds.svg') top center / 100% auto no-repeat,
    url('../assets/category/trail.svg') top right / 65% auto no-repeat, linear-gradient(#dff5ff, white);
}
.sheet-title { display: flex; height: 64px; align-items: center; padding: 0 9px; justify-content: space-between; }
.sheet-title h3 { font-size: 18px; box-shadow: inset 0 -5px #ffdb7a; }
.sheet-title img { width: 29%; max-height: 66px; }
.choices { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 9px; }
.choice {
  display: grid; align-content: center; justify-items: center; gap: 3px; padding: 6px 3px; min-height: 82px;
  border: 1px solid #c8e5fb; border-radius: 16px; background: #e4f4ff; color: #1d3a57;
  font-size: 14px; font-weight: 650; text-align: center; overflow-wrap: anywhere;
}
.choice img { width: 44px; height: 44px; max-width: 100%; }
.choice[data-code=used] { background: #fff3dd; border-color: #f8dfab; }
.choice[data-code=help] { background: #f0eeff; border-color: #e0dbff; }
.choice[data-code=talk] { background: #fff0e9; border-color: #ffdbce; }
.choice[data-code=social] { background: #ffeef4; border-color: #ffd8e6; }
.choice[data-code=group] { background: #e4f8f3; border-color: #c4ecdf; }
.note { width: 100%; padding: 14px 0; color: #445b74; font-size: 14px; overflow-wrap: anywhere; }
.note h3 { display: flex; align-items: center; gap: 8px; color: #263f57; }
.note .wall-icon { color: var(--el-color-primary); }
@media (max-width: 1200px) {
  .category-preview { border-left: 0; border-top: 1px solid var(--hairline); }
}
@media (max-width: 420px) {
  .sheet { padding: 6px; }
  .choice { font-size: 12px; }
  .choices { gap: 5px; }
}
</style>
