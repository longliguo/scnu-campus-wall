import { request, imageUrl } from './client'
import type { Page } from './protocol'
export interface ChatMessage { id: string; conversationId: string; seq: string; senderId: string; clientMessageId: string; content: string; createdAt: string }
export interface ChatConversation { id: string; peerId: string; name: string; avatar: string; readSeq: string; peerReadSeq: string; unread: number; latest: ChatMessage | null; activityTime: string | null }
export const chatApi = {
  unreadCount: () => request<{ count: number }>('/chats/unread-count'),
  create: (peerId: string) => request<ChatConversation>('/chats', 'POST', { peerId }),
  get: (id: string) => request<ChatConversation>(`/chats/${id}`),
  list: (cursor?: string) => request<Page<ChatConversation>>('/chats', 'GET', cursor ? { cursor } : {}),
  messages: (id: string, beforeSeq?: string, afterSeq?: string) => request<Page<ChatMessage>>(`/chats/${id}/messages`, 'GET',
    { ...(beforeSeq !== undefined ? { beforeSeq } : {}), ...(afterSeq !== undefined ? { afterSeq } : {}) }),
  send: (id: string, clientMessageId: string, content: string) => request<ChatMessage>(`/chats/${id}/messages`, 'POST', { clientMessageId, content }),
  read: (id: string, throughSeq: string) => request<{ throughSeq: string }>(`/chats/${id}/read`, 'PUT', { throughSeq }),
}
export function chatSocketUrl() {
  let base = imageUrl('')
  // #ifdef H5
  base = imageUrl('/') || '/'
  base = new URL(base, window.location.href).origin
  // #endif
  // #ifndef H5
  base = imageUrl('/').replace(/\/$/, '')
  // #endif
  return base.replace(/^http/, 'ws') + '/ws/chat'
}
