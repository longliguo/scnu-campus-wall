import { onMounted, onUnmounted, shallowRef } from 'vue'
import { request, message } from './api'

export function usePagedList<T>(path: string, filters: () => Record<string, string>) {
  const items = shallowRef<T[]>([])
  const loading = shallowRef(false)
  const page = shallowRef(1)
  const total = shallowRef(0)
  const error = shallowRef('')
  let requestedPage = 1
  let generation = 0
  let controller: AbortController | null = null
  async function go(target: number) {
    requestedPage = target
    const current = ++generation
    controller?.abort()
    controller = new AbortController()
    const signal = controller.signal
    loading.value = true
    error.value = ''
    try {
      const query = new URLSearchParams({ ...filters(), size: '20', page: String(target) })
      const result = await request<{ items: T[]; total: number }>(path + '/pages?' + query, 'GET', undefined, signal)
      if (current !== generation) return
      const last = Math.max(1, Math.ceil(result.total / 20))
      if (target > last) { await go(last); return }
      items.value = result.items
      total.value = result.total
      page.value = target
    } catch (failure) {
      if (current === generation && !signal.aborted) error.value = message(failure)
    } finally { if (current === generation) loading.value = false }
  }
  const refresh = () => go(1)
  const retry = () => go(requestedPage)
  onMounted(refresh)
  onUnmounted(() => { generation++; controller?.abort() })
  return { items, loading, page, total, error, refresh, retry, go }
}
