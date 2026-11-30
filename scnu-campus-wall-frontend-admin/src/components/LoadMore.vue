<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, shallowRef, watch } from 'vue'
const props = defineProps<{ loading: boolean; hasMore: boolean; error: string; empty: boolean }>()
const emit = defineEmits<{ more: []; retry: [] }>()
const sentinel = shallowRef<HTMLElement | null>(null)
let observer: IntersectionObserver | null = null
function maybeLoad() {
  if (!props.loading && props.hasMore && !props.error && sentinel.value && sentinel.value.getBoundingClientRect().top <= window.innerHeight + 120) emit('more')
}
onMounted(() => { observer = new IntersectionObserver(maybeLoad, { rootMargin: '120px' }); if (sentinel.value) observer.observe(sentinel.value) })
watch(() => props.loading, async () => { await nextTick(); maybeLoad() })
onUnmounted(() => observer?.disconnect())
</script>

<template>
  <div ref="sentinel" class="list-footer" aria-live="polite">
    <p v-if="loading">正在加载…</p>
    <template v-else-if="error"><p role="alert">{{ error }}</p><button @click="emit('retry')">重试加载</button></template>
    <p v-else-if="empty">暂无内容</p>
    <button v-else-if="hasMore" @click="emit('more')">加载更多</button>
    <p v-else>已加载全部内容</p>
  </div>
</template>
