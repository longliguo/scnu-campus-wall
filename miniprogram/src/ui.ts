import { session } from './api/client'

const notificationKey = 'campus-wall-notifications-enabled'

export function noticesReadThrough(user: string, type: 'like' | 'comment') {
  const key = 'campus-wall-notices-read-' + user
  return Math.max(Number(uni.getStorageSync(key + '-' + type)) || 0, Number(uni.getStorageSync(key)) || 0)
}

export function markNoticesRead(user: string, type: 'like' | 'comment', through: number) {
  uni.setStorageSync('campus-wall-notices-read-' + user + '-' + type, Math.max(noticesReadThrough(user, type), through))
  uni.$emit('campus-wall-notices-read')
}

export function notificationEnabled() {
  return uni.getStorageSync(notificationKey) === true
}

export function openNotificationSettings(onEnabled: () => void) {
  uni.showModal({
    title: '开启通知',
    content: '联调版可在本机标记为已开启。收到的互动可在消息页查看。',
    confirmText: '开启',
    success(result) {
      if (!result.confirm) return
      uni.setStorageSync(notificationKey, true)
      onEnabled()
    },
  })
}

export function clearBrowseCache() {
  uni.removeStorageSync('campus-wall-search')
  uni.removeStorageSync('campus-wall-category')
  uni.showToast({ title: '已清理搜索与分类记录', icon: 'none' })
}

export function openPost(id: number, commentId?: number | null) {
  const suffix = commentId ? `&commentId=${commentId}` : ''
  uni.navigateTo({ url: `/pages/post/index?id=${id}${suffix}` })
}

export function requireSession() {
  if (session.value) return true
  uni.showModal({
    title: '选择联调身份',
    content: '登录后可以发帖、互动和查看个人记录。',
    confirmText: '去登录',
    success(result) {
      if (result.confirm) uni.reLaunch({ url: '/pages/mine/index' })
    },
  })
  return false
}

export function displayTime(value: string) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (number: number) => String(number).padStart(2, '0')
  return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function relativeTime(value: string) {
  const minutes = Math.floor((Date.now() - Date.parse(value)) / 60000)
  if (!Number.isFinite(minutes) || minutes >= 1440) return displayTime(value)
  if (minutes < 1) return '刚刚'
  return minutes < 60 ? `${minutes}分钟前` : `${Math.floor(minutes / 60)}小时前`
}
