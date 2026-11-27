export interface Page<T> {
  items: T[]
  hasMore: boolean
  nextCursor?: string | null
}

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

export function decodeResponse<T>(status: number, data: unknown): T {
  if (status >= 200 && status < 300) return data as T
  const detail = data && typeof data === 'object' && 'message' in data ? data.message : undefined
  throw new ApiError(status, typeof detail === 'string' ? detail : `请求失败（${status}）`)
}

export function decodeUpload(status: number, raw: string): string {
  let value: unknown
  try {
    value = JSON.parse(raw)
  } catch {
    decodeResponse(status, undefined)
    throw new Error('图片上传响应异常')
  }
  const result = decodeResponse<{ url?: unknown } | null>(status, value)
  if (typeof result?.url !== 'string') throw new Error('图片上传响应异常')
  return result.url
}

export function requirePage<T>(page: Page<T>): Page<T> {
  if (!page || !Array.isArray(page.items) || typeof page.hasMore !== 'boolean') throw new Error('分页响应异常，请重试')
  return page
}

export function mergePage<T extends { id: string | number }>(previous: T[], page: Page<T>, refresh: boolean): Page<T> {
  requirePage(page)
  if (refresh) return page
  const items = new Map(previous.map(item => [item.id, item]))
  for (const item of page.items) items.set(item.id, item)
  return { items: Array.from(items.values()), hasMore: page.hasMore }
}
