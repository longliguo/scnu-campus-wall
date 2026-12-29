<script setup lang="ts">
import { shallowRef, watch } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useChats } from '../composables/useChats'
import { api } from '../api/community'
import { session, showError } from '../api/client'
import { useInboxSummary } from '../composables/useInboxSummary'
import type { Category } from '../api/types'
import { requireSession } from '../ui'
import WallIcon from './WallIcon.vue'
import CategorySheet from './CategorySheet.vue'

const props = defineProps<{ active?: 'campus' | 'discover' | 'messages' | 'mine' }>()
const emit = defineEmits<{ leave: [] }>()
const tabs = [
  { key: 'campus', label: '校园' },
  { key: 'discover', label: '发现' },
  { key: 'publish', label: '发布' },
  { key: 'messages', label: '消息' },
  { key: 'mine', label: '我的' },
]
const categories = shallowRef<Category[]>([])
const show = shallowRef(false)
const loading = shallowRef(false)
const { unreadCount } = useInboxSummary()
const { connect } = useChats()
watch(session, connect, { immediate: true })
onShow(connect)

async function select(key: string) {
  if (key === props.active) return
  if (key !== 'publish') {
    emit('leave')
    uni.reLaunch({ url: `/pages/${key}/index` })
    return
  }
  if (!requireSession() || loading.value) return
  show.value = true
  if (categories.value.length) return
  loading.value = true
  try { categories.value = (await api.categories()).filter(item => item.publishable) }
  catch (error) { show.value = false; showError(error) }
  finally { loading.value = false }
}

function publish(category: string) {
  show.value = false
  uni.navigateTo({ url: `/pages/publish/index?category=${category}` })
}
</script>

<template>
  <view class="wall-fixed nav campus-nav">
    <button v-for="tab in tabs" :key="tab.key" class="nav-item"
      :class="{ current: tab.key === active }" :aria-current="tab.key === active ? 'page' : undefined"
      :aria-label="tab.label" @tap="select(tab.key)">
      <view v-if="tab.key === 'publish'" class="plus"><WallIcon name="plus" /></view>
      <template v-else>
        <view class="nav-icon-wrap">
          <WallIcon :name="tab.key === 'campus' && active === 'campus' ? 'campus/home' : tab.key + (tab.key === active ? '-active' : '')" />
          <text v-if="tab.key === 'messages' && unreadCount" class="nav-badge">{{ Math.min(99, unreadCount) }}</text>
        </view>
        <text class="nav-label">{{ tab.label }}</text>
      </template>
    </button>
  </view>
  <CategorySheet v-if="show" title="选择发布分类" :categories="categories" :loading="loading"
    @select="publish" @close="show = false" />
</template>

<style scoped>
.nav { bottom: 0; z-index: 10; display: grid; grid-template-columns: repeat(5, 1fr); height: var(--wall-nav-height); padding-bottom: env(safe-area-inset-bottom); background: #fff; border-top: 1px solid var(--wall-border); }
.nav-item { display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 3px; width: 100%; min-width: 0; margin: 0; padding: 0; overflow: visible; border-radius: 0; color: var(--wall-muted); background: transparent; font-size: 11px; }
.nav-icon-wrap { position: relative; width: 23px; height: 23px; }
.nav-icon-wrap :deep(.wall-icon) { width: 23px; height: 23px; }
.nav-label { line-height: 15px; white-space: nowrap; }
.nav-badge { position: absolute; top: -4px; left: 16px; display: flex; align-items: center; justify-content: center; box-sizing: border-box; min-width: 16px; height: 16px; padding: 0 3px; border: 1px solid #fff; border-radius: 10px; color: #fff; background: #d93127; font-size: 10px; line-height: 1; white-space: nowrap; }
.current { color: var(--wall-primary); font-weight: 650; }
.plus { display: flex; align-items: center; justify-content: center; width: 44px; height: 44px; border-radius: 50%; background: linear-gradient(145deg, #1786d2, var(--wall-primary)); box-shadow: 0 3px 8px #005a9c30; }
.plus :deep(.wall-icon) { width: 25px; height: 25px; }
.campus-nav { --wall-primary: #076dc2; --wall-muted: #637791; border-top-color: #e9f0f7; }
.campus-nav .plus { width: 47px; height: 47px; transform: translateY(-6px); background: linear-gradient(140deg, #4dc1ff, #076edd 79%); box-shadow: 0 0 0 4px #fff, 0 5px 11px #176edd44, inset 0 2px 1px #b8eeff66; }
.campus-nav .plus :deep(.wall-icon) { width: 28px; height: 28px; }
.campus-nav .nav-badge { top: -5px; left: 13px; min-width: 19px; height: 19px; padding: 0 4px; border-width: 2px; background: #ef4963; font-weight: 650; }
</style>
