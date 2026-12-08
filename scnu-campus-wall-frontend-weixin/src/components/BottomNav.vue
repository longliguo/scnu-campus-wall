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
  <view class="wall-fixed nav">
    <button v-for="tab in tabs" :key="tab.key" class="nav-item"
      :class="{ current: tab.key === active, publish: tab.key === 'publish' }"
      :aria-label="tab.label" @tap="select(tab.key)">
      <view v-if="tab.key === 'publish'" class="plus"><WallIcon name="plus" /></view>
      <template v-else>
        <view class="nav-icon-wrap">
          <WallIcon class="nav-icon" :name="tab.key + (tab.key === active ? '-active' : '')" />
          <text v-if="tab.key === 'messages' && unreadCount" class="nav-badge">{{ Math.min(99, unreadCount) }}</text>
        </view>
        <text class="nav-label">{{ tab.label }}</text>
      </template>
    </button>
  </view>
  <CategorySheet v-if="show" title="选择发布的分类" :categories="categories" :loading="loading"
    @select="publish" @close="show = false" />
</template>

<style scoped>
.nav { bottom: 0; z-index: 10; display: grid; grid-template-columns: repeat(5, 1fr); background: #fff; border-top: 1rpx solid var(--wall-border); padding: 12rpx 0 calc(12rpx + env(safe-area-inset-bottom)); }
.nav-item { position: relative; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6rpx; height: 92rpx; width: 100%; min-width: 0; margin: 0; padding: 0; overflow: visible; border-radius: 0; color: var(--wall-muted); background: transparent; font-size: 21rpx; }
.nav-icon-wrap { position: relative; flex: none; display: flex; align-items: center; justify-content: center; width: 44rpx; height: 44rpx; }
.nav-label { line-height: 26rpx; white-space: nowrap; }
.nav-badge { position: absolute; z-index: 1; top: -5rpx; left: 34rpx; display: flex; align-items: center; justify-content: center; box-sizing: border-box; min-width: 28rpx; height: 28rpx; padding: 0 6rpx; border: 2rpx solid #fff; border-radius: 20rpx; color: #fff; background: #f42e24; font-size: 17rpx; line-height: 1; white-space: nowrap; }
.current { color: var(--wall-primary); font-weight: 650; }
.nav-icon { width: 44rpx; height: 44rpx; }
.publish { justify-content: flex-start; overflow: visible; }
.plus { display: flex; align-items: center; justify-content: center; width: 72rpx; height: 72rpx; margin-top: -14rpx; border-radius: 50%; background: var(--wall-primary); box-shadow: 0 0 0 7rpx #fff; }
.plus .wall-icon { width: 45rpx; height: 45rpx; }
</style>
