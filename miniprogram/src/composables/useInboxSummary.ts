import { computed, shallowRef } from 'vue'
import { session } from '../api/client'
import { api } from '../api/community'
import type { Notice } from '../api/types'

const user = shallowRef('')
const liked = shallowRef<Notice[]>([])
const commented = shallowRef<Notice[]>([])
let running: Promise<void> | undefined
let activeToken = ''

const unreadLikes = computed(() => session.value === activeToken ? liked.value : [])
const unreadComments = computed(() => session.value === activeToken ? commented.value : [])
const unreadCount = computed(() => unreadLikes.value.length + unreadComments.value.length)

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

function refresh(force = false): Promise<void> {
  const token = session.value
  if (running && token === activeToken) {
    if (!force) return running
    return running.catch(() => {}).then(() => { if (token === session.value) return refresh() })
  }
  if (activeToken !== token) {
    activeToken = token
    user.value = ''
    liked.value = []
    commented.value = []
  }
  const task = load(token).finally(() => { if (running === task) running = undefined })
  running = task
  return task
}

export function useInboxSummary() {
  return { user, unreadLikes, unreadComments, unreadCount, refresh }
}
