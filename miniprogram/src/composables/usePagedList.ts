import { shallowRef } from 'vue'
import { message } from '../api/client'
import { mergePage, type Page } from '../api/protocol'

export type ListSnapshot<T> = { items: T[]; hasMore: boolean; page: number }

export function usePagedList<T extends { id: string | number }>(fetchPage: (page: number) => Promise<Page<T>>, initial?: ListSnapshot<T>) {
  const items = shallowRef<T[]>(initial?.items ?? [])
  const hasMore = shallowRef(initial?.hasMore ?? false)
  const loading = shallowRef(false)
  const error = shallowRef('')
  let page = initial?.page ?? 0
  let generation = 0

  function clear() {
    generation++
    items.value = []
    page = 0
    hasMore.value = false
    loading.value = false
    error.value = ''
  }

  async function load(refresh = true) {
    if (!refresh && (loading.value || !hasMore.value)) return
    const run = ++generation
    const target = refresh ? 1 : page + 1
    loading.value = true
    error.value = ''
    try {
      const result = await fetchPage(target)
      if (run !== generation) return
      const merged = mergePage(items.value, result, refresh)
      items.value = merged.items
      hasMore.value = merged.hasMore
      page = target
    } catch (cause) {
      if (run === generation) error.value = message(cause)
    } finally {
      if (run === generation) loading.value = false
    }
  }

  const snapshot = (): ListSnapshot<T> => ({ items: items.value, hasMore: hasMore.value, page })
  return { snapshot, items, hasMore, loading, error, clear, load }
}
