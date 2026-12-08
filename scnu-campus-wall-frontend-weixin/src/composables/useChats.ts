import { ref, watch } from 'vue'
import { session } from '../api/client'
import { applyInboxCounts } from './useInboxSummary'
import { chatApi, chatSocketUrl, type ChatMessage, type ChatConversation } from '../api/chat'
import { compareSeq, contiguousSeq, mergeMessages, maxSeq } from '../api/chat-sync'

const chats = ref<ChatConversation[]>([])
const messages = ref<Record<string, ChatMessage[]>>({})
const status = ref('未连接')
const userId = ref('')
const revision = ref(0)
let socket: UniApp.SocketTask | undefined
let heartbeat: ReturnType<typeof setInterval> | undefined
let reconnect: ReturnType<typeof setTimeout> | undefined
let attempts = 0
let generation = 0
let lastPong = 0
let cursor: string | undefined
let refreshPending = false
const hasMore = ref(false)
const loading = ref(false)
const error = ref('')
const anchors: Record<string, string> = {}
const syncing = new Set<string>()
const listeners = new Set<() => void>()
function notify() { revision.value++; listeners.forEach(listener => listener()) }
function merge(rows: ChatMessage[]) {
  for (const row of rows) messages.value[row.conversationId] = mergeMessages(messages.value[row.conversationId] || [], [row])
}
function stop() {
  generation++
  clearInterval(heartbeat); clearTimeout(reconnect)
  const previous = socket; socket = undefined; previous?.close({})
  status.value = '未连接'
}
watch(session, () => {
  stop(); chats.value = []; messages.value = {}; userId.value = ''; cursor = undefined
  loading.value = false; refreshPending = false; hasMore.value = false; error.value = ''
  Object.keys(anchors).forEach(key => delete anchors[key]); syncing.clear()
  if (session.value) connect()
})
function connect() {
  if (!session.value) return
  if (socket && Date.now() - lastPong > 60000) {
    const stale = socket; socket = undefined; stale.close({}); clearInterval(heartbeat)
  }
  if (socket) return
  const token = session.value, version = generation
  status.value = '连接中'
  const task = uni.connectSocket({ url: chatSocketUrl(), complete() {} })
  socket = task
  lastPong = Date.now()
  task.onOpen(() => { if (version === generation) task.send({ data: JSON.stringify({ type: 'AUTH', data: { token } }) }) })
  task.onMessage(event => {
    if (version !== generation || socket !== task) return
    try {
      const envelope = JSON.parse(String(event.data))
      if (envelope.type === 'AUTH_OK') {
        userId.value = envelope.data.userId; status.value = '已连接'; attempts = 0
        clearInterval(heartbeat)
        heartbeat = setInterval(() => {
          if (Date.now() - lastPong > 60000) { task.close({}); disconnected(); return }
          task.send({ data: JSON.stringify({ type: 'PING' }) })
        }, 25000)
        void refresh(false, true).catch(() => {})
        for (const id of Object.keys(anchors)) void sync(id).catch(() => { status.value = '消息同步失败，请重试' })
      } else if (envelope.type === 'INBOX_COUNTS') {
        applyInboxCounts(token, envelope.data)
      } else if (envelope.type === 'PONG') {
        lastPong = Date.now()
      } else if (envelope.type === 'MESSAGE') {
        const row = envelope.data as ChatMessage
        merge([row]); notify()
        void refresh(false, true).catch(() => {})
        if (anchors[row.conversationId] !== undefined) void sync(row.conversationId).catch(() => { status.value = '消息同步失败，请重试' })
      } else if (envelope.type === 'READ') {
        const row = chats.value.find(chat => chat.id === envelope.data.conversationId)
        if (row) {
          if (envelope.data.readerId === userId.value) {
            row.readSeq = maxSeq(row.readSeq, envelope.data.throughSeq)
            if (!row.latest || compareSeq(row.readSeq, row.latest.seq) >= 0) row.unread = 0
            else void refresh(false, true).catch(() => {})
          } else row.peerReadSeq = maxSeq(row.peerReadSeq, envelope.data.throughSeq)
        }
        notify()
      } else if (envelope.type === 'ERROR' && envelope.data.code === 'UNAUTHENTICATED') {
        stop(); status.value = '登录已失效，请重新登录'
      }
    } catch { status.value = '消息解析失败，请刷新重试' }
  })
  const disconnected = () => {
    if (version !== generation || socket !== task) return
    socket = undefined; clearInterval(heartbeat); status.value = '连接中断，正在重连'
    reconnect = setTimeout(connect, Math.min(30000, 1000 * 2 ** Math.min(attempts++, 5)))
  }
  task.onClose(disconnected); task.onError(() => { task.close({}); disconnected() })
}
async function refresh(append = false, live = false) {
  if (!session.value) return
  if (loading.value) { refreshPending = true; return }
  const version = generation
  loading.value = true; error.value = ''
  try {
    const page = await chatApi.list(append ? cursor : undefined)
    if (version !== generation) return
    for (const row of page.items) {
      const previous = chats.value.find(item => item.id === row.id)
      if (previous) {
        row.readSeq = maxSeq(previous.readSeq || '0', row.readSeq || '0')
        row.peerReadSeq = maxSeq(previous.peerReadSeq || '0', row.peerReadSeq || '0')
        if (row.latest && compareSeq(row.readSeq, row.latest.seq) >= 0) row.unread = 0
      }
    }
    const ids = new Set(page.items.map(row => row.id))
    chats.value = append ? [...chats.value.filter(row => !ids.has(row.id)), ...page.items]
      : live ? [...page.items, ...chats.value.filter(row => !ids.has(row.id))] : page.items
    if (!live) { cursor = page.nextCursor || undefined; hasMore.value = page.hasMore }
  } catch (cause) { if (version === generation) error.value = cause instanceof Error ? cause.message : '会话加载失败'; throw cause }
  finally {
    if (version === generation) {
      loading.value = false
      if (refreshPending) { refreshPending = false; void refresh(false, true).catch(() => {}) }
    }
  }
}
async function open(id: string) {
  connect()
  const version = generation
  const [chat, page] = await Promise.all([chatApi.get(id), chatApi.messages(id)])
  if (version !== generation) throw new Error('登录身份已变化')
  if (!chats.value.some(row => row.id === id)) chats.value.push(chat)
  else chats.value = chats.value.map(row => row.id === id ? chat : row)
  merge(page.items)
  anchors[id] = page.items[page.items.length - 1]?.seq || '0'
  await sync(id)
  return { chat, hasMore: page.hasMore, cursor: page.nextCursor || undefined }
}
async function sync(id: string) {
  const key = generation + ':' + id
  if (syncing.has(key) || anchors[id] === undefined) return
  const version = generation; syncing.add(key)
  try {
    let more = true
    while (more && version === generation) {
      const page = await chatApi.messages(id, undefined, anchors[id])
      if (version !== generation) return
      merge(page.items)
      anchors[id] = contiguousSeq(messages.value[id] || [], anchors[id])
      more = page.hasMore
    }
    notify()
  } finally { syncing.delete(key) }
}
async function older(id: string, before: string) {
  const version = generation, page = await chatApi.messages(id, before)
  if (version === generation) merge(page.items)
  return page
}
async function send(id: string, clientId: string, text: string) {
  const version = generation, row = await chatApi.send(id, clientId, text)
  if (version !== generation) throw new Error('登录身份已变化')
  merge([row]); void refresh(false, true).catch(() => {}); await sync(id); return row
}
async function read(id: string, seq: string) {
  const continuous = anchors[id]
  if (continuous === undefined) return
  if (compareSeq(seq, continuous) > 0) seq = continuous
  const version = generation, previous = chats.value.find(item => item.id === id)
  if (previous && compareSeq(previous.readSeq, seq) >= 0) return
  const result = await chatApi.read(id, seq)
  if (version !== generation) return
  const row = chats.value.find(item => item.id === id)
  if (row) {
    row.readSeq = maxSeq(row.readSeq, result.throughSeq)
    if (!row.latest || compareSeq(row.readSeq, row.latest.seq) >= 0) row.unread = 0
    else void refresh(false, true).catch(() => {})
  }
  notify()
}
export function useChats() { return { chats, messages, status, userId, hasMore, loading, error, revision, connect, refresh, open, older, send, read, sync, listeners } }
export function chatTime(value?: string | null) { return value ? new Date(value).toLocaleString('zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' }) : '' }
export function messageId() { return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, c => { const r = Math.floor(Math.random() * 16); return (c === 'x' ? r : (r & 3) | 8).toString(16) }) }
