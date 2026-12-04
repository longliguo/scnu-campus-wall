import { request, setSession } from './client'
import { requirePage, type Page } from './protocol'
import type { AuditReceipt, Category, Comment, CommentReaction, Notice, Post, Profile, PublishInput, Reaction } from './types'

export const api = {
  async login(account: string) {
    const result = await request<{ token: string }>('/dev/sessions', 'POST', { account }, false)
    setSession(result.token)
  },
  categories: () => request<Category[]>('/categories'),
  posts: (page: number, category = '', q = '', cursor?: string) =>
    request<Page<Post>>('/posts', 'GET', { page, category, q, cursor }, true, q ? 5000 : undefined),
  hot: () => request<Page<Post>>('/posts/hot').then(requirePage),
  post: (id: string) => request<Post>(`/posts/${id}`),
  publish: (input: PublishInput) => request<AuditReceipt>('/posts', 'POST', input),
  comments: (id: string, sort: 'heat' | 'time', page: number, cursor?: string) =>
    request<Page<Comment>>(`/posts/${id}/comments`, 'GET', { sort, page, cursor }),
  replies: (id: string, rootId: string, cursor?: string) =>
    request<Page<Comment>>(`/posts/${id}/comments/${rootId}/replies`, 'GET', { cursor }),
  commentThread: (id: string, commentId: string) =>
    request<Comment>(`/posts/${id}/comments/${commentId}/thread`),
  comment: (id: string, content: string, replyToCommentId?: string, images: string[] = []) =>
    request<AuditReceipt>(`/posts/${id}/comments`, 'POST', { content, replyToCommentId, images }),
  likeComment: (id: string, commentId: string, active: boolean) =>
    request<CommentReaction>(`/posts/${id}/comments/${commentId}/like`, 'PUT', { active }),
  removePost: (id: string) => request<void>(`/posts/${id}`, 'DELETE'),
  toggle: (id: string, kind: 'like' | 'favorite', active: boolean) =>
    request<Reaction>(`/posts/${id}/${kind}`, 'PUT', { active }),
  reportTarget: (postId: string) => request<Post>(`/posts/${postId}/report-target`),
  report: (postId: string, type: string, reason: string, images: string[]) =>
    request<{ created: boolean }>('/reports', 'POST', { postId, type, reason, images }),
  notices: (type: 'like' | 'comment', page: number, unreadOnly = false, cursor?: string) =>
    request<Page<Notice>>('/me/notifications', 'GET', { type, page, unreadOnly, cursor }),
  unreadCount: (type: 'like' | 'comment') => request<{ count: number }>('/me/notifications/unread-count', 'GET', { type }),
  markNoticesRead: (type?: 'like' | 'comment', throughNotificationId?: string) =>
    request<void>('/me/notifications/read', 'PUT', { type, throughNotificationId }),
  mine: () => request<Profile>('/me'),
  edit: (nickname: string, avatar: string) => request<AuditReceipt>('/me', 'PUT', { nickname, avatar }),
  verify: (role: string) =>
    request<Profile>('/me/verification', 'POST', { role, sample: 'demo', accepted: true }),
  ownPosts: async (page: number) => {
    const result = requirePage(await request<Page<{ post: Post; status: AuditReceipt['status']; reason: string }>>('/me/post-records', 'GET', { page, size: 20 }))
    return { ...result, items: result.items.map(item => ({ ...item.post, auditStatus: item.status, auditReason: item.reason })) }
  },
  activity: (kind: 'posts' | 'favorites', page: number, cursor?: string) => request<Page<Post>>(`/me/${kind}`, 'GET', { page, cursor }),
  feedback: (content: string) => request<void>('/feedback', 'POST', { content }),
}
