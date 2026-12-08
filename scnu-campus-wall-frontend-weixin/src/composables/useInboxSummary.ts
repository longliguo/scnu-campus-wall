import { computed, shallowRef } from 'vue'
import { session } from '../api/client'
import { api } from '../api/community'
import type { Notice } from '../api/types'

const user = shallowRef('')
const liked = shallowRef<Notice[]>([])
const commented = shallowRef<Notice[]>([])
export interface InboxCounts { like: number; comment: number; chat: number }
const counts = shallowRef<InboxCounts>({ like: 0, comment: 0, chat: 0 })
let running: Promise<void> | undefined
const activeToken = shallowRef('')

const unreadLikes = computed(() => session.value === activeToken.value ? liked.value : [])
const unreadComments = computed(() => session.value === activeToken.value ? commented.value : [])
const unreadLikeCount = computed(() => session.value === activeToken.value ? counts.value.like : 0)
const unreadCommentCount = computed(() => session.value === activeToken.value ? counts.value.comment : 0)
const unreadCount = computed(() => unreadLikeCount.value + unreadCommentCount.value + (session.value === activeToken.value ? counts.value.chat : 0))

async function load(token: string) {
  if (!token) return
  const [profile, likes, comments] = await Promise.all([
    api.mine(), api.notices('like', 1, true), api.notices('comment', 1, true),
  ])
  if (token !== session.value) return
  user.value = profile.id
  liked.value = likes.items
  commented.value = comments.items
}

function activate(token: string) {
  if (activeToken.value !== token) {
    activeToken.value = token
    counts.value = { like: 0, comment: 0, chat: 0 }
    user.value = ''
    liked.value = []
    commented.value = []
  }
}

export function applyInboxCounts(token: string, snapshot: InboxCounts) {
  if (token !== session.value) return
  activate(token)
  counts.value = snapshot
}

function refresh(force = false): Promise<void> {
  const token = session.value
  if (running && token === activeToken.value) {
    if (!force) return running
    return running.catch(() => {}).then(() => { if (token === session.value) return refresh() })
  }
  activate(token)
  const task = load(token).finally(() => { if (running === task) running = undefined })
  running = task
  return task
}

export function useInboxSummary() {
  return { user, unreadLikes, unreadComments, unreadLikeCount, unreadCommentCount, unreadCount, refresh }
}
