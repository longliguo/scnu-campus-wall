import { computed, shallowRef } from 'vue'
import { session } from '../api/client'
import { api } from '../api/community'
import type { Notice } from '../api/types'

const user = shallowRef('')
const liked = shallowRef<Notice[]>([])
const commented = shallowRef<Notice[]>([])
const counts = shallowRef({ like: 0, comment: 0 })
let running: Promise<void> | undefined
let activeToken = ''

const unreadLikes = computed(() => session.value === activeToken ? liked.value : [])
const unreadComments = computed(() => session.value === activeToken ? commented.value : [])
const unreadLikeCount = computed(() => session.value === activeToken ? counts.value.like : 0)
const unreadCommentCount = computed(() => session.value === activeToken ? counts.value.comment : 0)
const unreadCount = computed(() => unreadLikeCount.value + unreadCommentCount.value)

async function load(token: string) {
  if (!token) return
  const [profile, likes, comments, likeCount, commentCount] = await Promise.all([
    api.mine(), api.notices('like', 1, true), api.notices('comment', 1, true),
    api.unreadCount('like'), api.unreadCount('comment'),
  ])
  if (token !== session.value) return
  counts.value = { like: likeCount.count, comment: commentCount.count }
  user.value = profile.id
  liked.value = likes.items
  commented.value = comments.items
}

function refresh(force = false): Promise<void> {
  const token = session.value
  if (running && token === activeToken) {
    if (!force) return running
    return running.catch(() => {}).then(() => { if (token === session.value) return refresh() })
  }
  if (activeToken !== token) {
    activeToken = token
    counts.value = { like: 0, comment: 0 }
    user.value = ''
    liked.value = []
    commented.value = []
  }
  const task = load(token).finally(() => { if (running === task) running = undefined })
  running = task
  return task
}

export function useInboxSummary() {
  return { user, unreadLikes, unreadComments, unreadLikeCount, unreadCommentCount, unreadCount, refresh }
}
