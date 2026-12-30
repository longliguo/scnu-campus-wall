<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, shallowRef, useTemplateRef, watch } from 'vue'
import { pages, type View } from '../navigation'
import WallIcon from './WallIcon.vue'

const props = defineProps<{ view: View }>()
const emit = defineEmits<{ navigate: [view: View] }>()
const bar = useTemplateRef<HTMLElement>('bar')
const more = useTemplateRef<HTMLButtonElement>('more')
const menu = useTemplateRef<HTMLElement>('menu')
const opened = shallowRef<View[]>([props.view])
const available = shallowRef(0)
const expanded = shallowRef(false)
const observer = new ResizeObserver(([entry]) => { available.value = entry.contentRect.width })
onMounted(() => observer.observe(bar.value!))
onUnmounted(() => observer.disconnect())

watch(() => props.view, key => {
  if (!opened.value.includes(key)) opened.value = [...opened.value, key]
  expanded.value = false
})

// 给当前页和溢出按钮优先留位，按打开顺序填充剩余空间。
const tabWidth = (key: View) => 57 + 15 * pages[key].length
const visible = computed(() => {
  const all = opened.value
  if (all.length === 1) return all
  const total = all.reduce((n, key) => n + tabWidth(key) + 3, 0)
  if (total + 39 <= available.value) return all
  let free = available.value - 58 - tabWidth(props.view)
  return all.filter(key => {
    if (key === props.view) return true
    const width = tabWidth(key) + 3
    if (free < width) return false
    free -= width
    return true
  })
})
const overflow = computed(() => opened.value.filter(key => !visible.value.includes(key)))
function focusActive() {
  nextTick(() => bar.value?.querySelector<HTMLButtonElement>('[aria-current="page"]')?.focus())
}
function close(key: View) {
  const index = opened.value.indexOf(key)
  opened.value = opened.value.filter(k => k !== key)
  if (key === props.view) emit('navigate', opened.value[index] ?? opened.value[index - 1])
  focusActive()
}
function choose(key: View) {
  expanded.value = false
  emit('navigate', key)
  focusActive()
}
function moveFocus(direction: number) {
  expanded.value = true
  nextTick(() => {
    const buttons = Array.from(menu.value!.querySelectorAll('button'))
    const index = buttons.findIndex(button => button === document.activeElement)
    buttons.at(index < 0 ? (direction > 0 ? 0 : -1) : (index + direction) % buttons.length)?.focus()
  })
}
function leave(event: FocusEvent) {
  if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) expanded.value = false
}
</script>

<template>
  <div ref="bar" class="page-tabs" role="group" aria-label="已打开的页面">
    <div v-for="key in visible" :key="key" class="page-tab" :class="{ active: key === view }"
      :style="{ width: tabWidth(key) + 'px' }">
      <button class="tab-select" :aria-current="key === view ? 'page' : undefined" :title="pages[key]" @click="emit('navigate', key)">
        <WallIcon :name="key" /><span>{{ pages[key] }}</span>
      </button>
      <button v-if="opened.length > 1" class="close-tab" :aria-label="'关闭' + pages[key]" @click="close(key)">
        <WallIcon name="close" />
      </button>
    </div>
    <div v-if="opened.length > 1" class="tab-picker" @focusout="leave"
      @keydown.esc="expanded = false; more?.focus()" @keydown.down.prevent="moveFocus(1)" @keydown.up.prevent="moveFocus(-1)">
      <button ref="more" class="more-tabs" :class="{ overflow: overflow.length }" :aria-expanded="expanded"
        :aria-label="overflow.length ? '查看其余 ' + overflow.length + ' 个页签' : '查看全部页签'" @click="expanded = !expanded">
        <span v-if="overflow.length">+{{ overflow.length }}</span><WallIcon name="chevron" />
      </button>
      <div v-if="expanded" ref="menu" class="tab-menu pop-menu">
        <button v-for="key in (overflow.length ? overflow : opened)" :key="key" :aria-current="key === view ? 'page' : undefined" @click="choose(key)">
          <WallIcon :name="key" />{{ pages[key] }}<WallIcon v-if="key === view" name="check" />
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.page-tabs {
  position: relative; isolation: isolate; display: flex; align-items: center;
  height: 100%; min-width: 0; padding: 0 10px 0 var(--gutter); gap: 3px;
}
/* 校景不占页签宽度，单独降透明度，不能盖住文字或截获点击。 */
.page-tabs::before {
  content: ''; position: absolute; z-index: -1; pointer-events: none;
  inset-block: 0; right: calc(var(--top) * .28); width: min(95%, var(--top) * 5.17);
  background: url('../assets/campus.webp') center 45% / cover no-repeat;
  opacity: .24;
  mask-image: linear-gradient(90deg, transparent, black 17%, black 88%, transparent),
    linear-gradient(to top, transparent, black 10%);
  mask-composite: intersect;
}
.page-tab, .tab-select, .more-tabs { display: flex; align-items: center; }
.page-tab { min-width: 0; height: 41px; padding-inline: 7px 4px; gap: 4px; border-radius: 11px; position: relative; color: #253e55; }
.page-tab:not(.active) + .page-tab:not(.active)::before {
  content: ''; position: absolute; left: -2px; width: 1px; height: 18px; background: #728da437;
}
.page-tab:hover { background: #ffffffcf; }
.page-tab.active, .more-tabs.overflow {
  background: white; color: var(--el-color-primary); font-weight: 650;
  box-shadow: 0 2px 7px #244c6710, inset 0 0 0 1px #d7e7f3; --icon-fill: #a4d6ff;
}
.tab-select { flex: 1; min-width: 0; height: 100%; gap: 4px; font-size: 14.75px; justify-content: center; }
.tab-select span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; text-shadow: 0 0 3px #fff, 0 1px 2px #fff; }
.tab-select .wall-icon { width: 18px; height: 18px; }
.page-tab:not(.active) .wall-icon { color: #405e78; }
.close-tab { flex: none; width: 20px; height: 26px; border-radius: 6px; color: #53697d; font-size: 11px; }
.close-tab:hover { color: var(--el-color-primary); background: #e3eef6; }
.tab-picker { position: relative; margin-left: 5px; flex: none; }
.more-tabs { width: 34px; height: 34px; justify-content: center; border-radius: 8px; color: #354f66; font-size: 14px; }
.more-tabs.overflow { width: 50px; gap: 3px; color: #344f66; }
.more-tabs .wall-icon { width: 15px; }
.more-tabs:hover, .more-tabs[aria-expanded=true] { color: var(--el-color-primary); background: #edf6ff; }
.more-tabs[aria-expanded=true] .wall-icon { transform: rotate(180deg); }
.tab-menu { width: min(225px, 80vw); }
.tab-menu button[aria-current] { color: var(--el-color-primary); background: #eaf5ff; }
.tab-menu .wall-icon:last-child { margin-left: auto; }
@media (max-width: 800px) {
  .page-tabs { grid-column: 1 / -1; grid-row: 2; --top: 54px; }
  .page-tabs::before { right: 0; }
  .tab-picker { position: static; }
  .tab-menu { right: var(--gutter); top: 100%; }
}
</style>
