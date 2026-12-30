export const pages = {
  audits: '内容审核',
  reports: '举报处理',
  posts: '帖子管理',
  comments: '评论管理',
  users: '用户管理',
  categories: '分类管理',
  feedback: '反馈管理',
  assistant: '校园墙助手',
} as const

export type View = keyof typeof pages
