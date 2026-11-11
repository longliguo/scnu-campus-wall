import { request, setSession } from './client'
import type { Page } from './protocol'
import type { Category, Comment, CommentReaction, Notice, Post, Profile, PublishInput, Reaction } from './types'

export const api = {
  async login(account: string) {
    const result = await request<{ token: string }>('/dev/sessions', 'POST', { account }, false)
    setSession(result.token)
  },
  categories: () => request<Category[]>('/categories'),
  posts: (page: number, category = '', q = '') =>
    request<Page<Post>>('/posts', 'GET', { page, category, q }),
  hot: () => request<Page<Post>>('/posts/hot'),
  post: (id: number) => request<Post>(`/posts/${id}`),
  publish: (input: PublishInput) => request<Post>('/posts', 'POST', input),
  comments: (id: number, sort: 'heat' | 'time', page: number) =>
    request<Page<Comment>>(`/posts/${id}/comments`, 'GET', { sort, page }),
  comment: (id: number, content: string, parentId?: number, images: string[] = []) =>
    request<Comment>(`/posts/${id}/comments`, 'POST', { content, parentId, images }),
  likeComment: (id: number, commentId: number, active: boolean) =>
    request<CommentReaction>(`/posts/${id}/comments/${commentId}/like`, 'PUT', { active }),
  removePost: (id: number) => request<void>(`/posts/${id}`, 'DELETE'),
  toggle: (id: number, kind: 'like' | 'favorite', active: boolean) =>
    request<Reaction>(`/posts/${id}/${kind}`, 'PUT', { active }),
  reportTarget: (postId: number) => request<Post>(`/posts/${postId}/report-target`),
  report: (postId: number, type: string, reason: string, images: string[]) =>
    request<{ created: boolean }>('/reports', 'POST', { postId, type, reason, images }),
  notices: (type: 'like' | 'comment', page: number) =>
    request<Page<Notice>>('/me/notifications', 'GET', { type, page }),
  mine: () => request<Profile>('/me'),
  edit: (nickname: string, avatar: string) => request<Profile>('/me', 'PUT', { nickname, avatar }),
  verify: (role: string) =>
    request<Profile>('/me/verification', 'POST', { role, sample: 'demo', accepted: true }),
  activity: (kind: 'posts' | 'favorites', page: number) => request<Page<Post>>(`/me/${kind}`, 'GET', { page }),
  feedback: (content: string) => request<void>('/feedback', 'POST', { content }),
}
