import { computed, shallowRef } from 'vue'
import { session } from '../api/client'
import { api } from '../api/community'
import type { Notice } from '../api/types'
import { noticesReadThrough } from '../ui'

const user = shallowRef('')
const liked = shallowRef<Notice[]>([])
const commented = shallowRef<Notice[]>([])
const likeReadThrough = shallowRef(0)
const commentReadThrough = shallowRef(0)
let running: Promise<void> | undefined
let activeToken = ''

function refreshReadMarkers() {
  likeReadThrough.value = noticesReadThrough(user.value, 'like')
  commentReadThrough.value = noticesReadThrough(user.value, 'comment')
}
uni.$on('campus-wall-notices-read', refreshReadMarkers)

function unread(items: Notice[], through: number) {
  return items.filter(notice => Date.parse(notice.createdAt) > through)
}

const unreadLikes = computed(() => session.value === activeToken ? unread(liked.value, likeReadThrough.value) : [])
const unreadComments = computed(() => session.value === activeToken ? unread(commented.value, commentReadThrough.value) : [])
const unreadCount = computed(() => unreadLikes.value.length + unreadComments.value.length)

async function load(token: string) {
  if (!token) return
  const [profile, likes, comments] = await Promise.all([api.mine(), api.notices('like', 1), api.notices('comment', 1)])
  if (token !== session.value) return
  user.value = profile.id
  refreshReadMarkers()
  liked.value = likes.items
  commented.value = comments.items
}

function refresh() {
  const token = session.value
  if (running && token === activeToken) return running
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
