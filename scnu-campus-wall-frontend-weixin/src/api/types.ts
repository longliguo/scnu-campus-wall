export interface Category { code: string; label: string; publishable: boolean }
export interface Profile {
  id: string
  nickname: string
  avatar: string
  verification: 'unverified' | 'verified'
  role: string
}
export interface Reaction {
  likes: number
  comments: number
  liked: boolean
  favorited: boolean
}
export interface Post extends Reaction {
  auditStatus?: AuditReceipt['status']
  auditReason?: string
  id: string
  authorId: string
  author: string
  authorVerified: boolean
  avatar: string
  category: string
  categoryLabel: string
  content: string
  images: string[]
  contactType: string
  contactAccount: string
  pinned: boolean
  createdAt: string
  views: number
}
export type CommentReaction = Pick<Reaction, 'likes' | 'liked'>

export interface Comment extends CommentReaction {
  id: string
  rootCommentId: string | null
  postAuthor: boolean
  authorVerified: boolean
  replyToAuthor: string | null
  replyToPostAuthor: boolean
  replyToVerified: boolean
  author: string
  avatar: string
  content: string
  images: string[]
  createdAt: string
  replies: Comment[]
  repliesHasMore: boolean
  repliesNextCursor: string | null
}
export interface Notice {
  id: string
  type: 'like' | 'comment'
  actor: string
  actorVerified: boolean
  avatar: string
  postId: string | null
  commentId: string | null
  postPreview: string
  postAvailable: boolean
  content: string
  createdAt: string
}
export interface PublishInput {
  category: string
  content: string
  images: string[]
  contactType: string
  contactAccount: string
}
export interface AuditReceipt { id: string; status: 'WAITING' | 'PROCESSING' | 'PENDING' | 'APPROVED' | 'REJECTED' | 'ERROR'; reason: string; resourceId: string | null }
