export interface Page<T> { items: T[]; hasMore: boolean; nextCursor: string | null }
export interface ContentItem { id: string; postId: string; authorId: string; content: string; images: string[]; createdAt: string }
export interface UserItem { id: string; userCode: string; nickname: string; banned: boolean; createdAt: string }
export interface CategoryItem { id: string; code: string; label: string; sortOrder: number; publishable: boolean }
export interface FeedbackItem { id: string; userId: string; content: string; status: string; processedBy: string | null; updatedAt: string; processingRemark: string | null; createdAt: string }
export interface ReportItem { id: string; postId: string; reporterId: string; type: string; reason: string; images: string[]; status: string; processedBy: string | null; processedAt: string | null; processingReason: string | null; createdAt: string }

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message) }
}
let csrf: { headerName: string; token: string } | null = null
async function read<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const body = await response.json().catch(() => ({})) as { message?: string }
    if (response.status === 401) window.dispatchEvent(new Event('admin-session-expired'))
    throw new ApiError(response.status, body.message || '请求失败，请重试')
  }
  const text = await response.text()
  return text ? JSON.parse(text) as T : undefined as T
}
async function initCsrf() {
  csrf = await read<{ headerName: string; token: string }>(await fetch('/api/admin/v1/csrf', { credentials: 'same-origin' }))
}
export async function request<T>(path: string, method = 'GET', body?: Record<string, string | boolean | number>, signal?: AbortSignal): Promise<T> {
  const headers: Record<string, string> = {}
  if (method !== 'GET') {
    if (!csrf) await initCsrf()
    headers[csrf!.headerName] = csrf!.token
    if (body) headers['Content-Type'] = 'application/json'
  }
  try {
    const response = await fetch('/api/admin/v1' + path, { method, headers, credentials: 'same-origin',
      body: body ? JSON.stringify(body) : undefined, signal })
    if (response.status === 403 && method !== 'GET') {
      // CSRF 检查早于身份鉴权；只校验会话，不自动重放删除、封禁等写请求。
      const identity = await fetch('/api/admin/v1/me', { credentials: 'same-origin', signal })
      if (identity.status === 401 || identity.status === 403) {
        csrf = null
        window.dispatchEvent(new Event('admin-session-expired'))
        throw new ApiError(401, '登录已失效，请重新登录')
      }
      if (identity.ok) await initCsrf()
    }
    return await read<T>(response)
  } catch (error) {
    if (error instanceof TypeError) throw new Error('无法连接服务，请稍后重试')
    throw error
  }
}
export async function login(username: string, password: string) {
  await initCsrf()
  await read<void>(await fetch('/api/admin/v1/login', { method: 'POST', credentials: 'same-origin',
    headers: { [csrf!.headerName]: csrf!.token }, body: new URLSearchParams({ username, password }) }))
  await initCsrf()
  return request<{ username: string }>('/me')
}
export function message(error: unknown) { return error instanceof TypeError ? '无法连接服务，请稍后重试' : error instanceof Error ? error.message : '操作失败，请重试' }
export function date(value: string | null) { return value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '—' }
