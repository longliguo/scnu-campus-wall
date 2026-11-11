export interface Category { code: string; label: string }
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
  id: number
  authorId: string
  author: string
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
  id: number
  parentId: number | null
  author: string
  avatar: string
  content: string
  images: string[]
  createdAt: string
  replies: Comment[]
}
export interface Notice {
  id: number
  type: 'like' | 'comment'
  actor: string
  avatar: string
  postId: number
  commentId: number | null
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
