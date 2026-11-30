import { onMounted, onUnmounted, shallowRef } from 'vue'
import { request, message, type Page } from './api'

export function usePagedList<T>(path: string, filters: () => Record<string, string>) {
  const items = shallowRef<T[]>([])
  const loading = shallowRef(false)
  const hasMore = shallowRef(false)
  const error = shallowRef('')
  let cursor: string | null = null
  let generation = 0
  let controller: AbortController | null = null
  async function load(reset = false) {
    if (!reset && (loading.value || !hasMore.value)) return
    if (reset) { generation++; controller?.abort(); cursor = null; items.value = []; hasMore.value = false }
    const current = generation
    controller = new AbortController()
    const signal = controller.signal
    loading.value = true
    error.value = ''
    try {
      const query = new URLSearchParams({ ...filters(), size: '20', ...(cursor ? { cursor } : {}) })
      const page = await request<Page<T>>(path + '?' + query, 'GET', undefined, signal)
      if (current !== generation) return
      items.value = [...items.value, ...page.items]
      hasMore.value = page.hasMore
      cursor = page.nextCursor
    } catch (failure) {
      if (current === generation && !signal.aborted) error.value = message(failure)
    } finally { if (current === generation) loading.value = false }
  }
  const refresh = () => load(true)
  const more = () => load(false)
  onMounted(refresh)
  onUnmounted(() => { generation++; controller?.abort() })
  return { items, loading, hasMore, error, refresh, more }
}
