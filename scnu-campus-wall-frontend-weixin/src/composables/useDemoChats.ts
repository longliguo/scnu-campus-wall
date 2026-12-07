import { ref } from 'vue'

interface DemoMessage { id: number; text: string; mine: boolean; time: string }
interface DemoChat { id: string; name: string; color: string; unread: number; time: string; messages: DemoMessage[] }

// 仅用于页面效果预览，不持久化；重新加载后恢复演示数据。
const chats = ref<DemoChat[]>([
  { id: '1', name: '晚风同学', color: '#e3eef9', unread: 2, time: '14:32', messages: [
    { id: 1, text: '你好呀，看到你发的校园散步帖子，照片拍得好好看！', mine: false, time: '14:28' },
    { id: 2, text: '谢谢！是在图书馆旁边拍的，傍晚的光线特别好。', mine: true, time: '14:30' },
    { id: 3, text: '原来是那里！下次我也去看看～', mine: false, time: '14:32' },
  ] },
  { id: '2', name: '图书馆常驻选手', color: '#e5efe8', unread: 1, time: '12:08', messages: [
    { id: 1, text: '同学，你出的那本高数教材还在吗？', mine: false, time: '12:05' },
    { id: 2, text: '还在的，书上有一些笔记，你介意吗？', mine: true, time: '12:06' },
    { id: 3, text: '不介意，请问明天下午方便在图书馆门口拿吗？', mine: false, time: '12:08' },
  ] },
  { id: '3', name: '小林今天不熬夜', color: '#f6eadf', unread: 0, time: '昨天', messages: [
    { id: 1, text: '周末一起去体育馆打羽毛球吗？', mine: false, time: '昨天 18:20' },
    { id: 2, text: '好呀，周六下午见！', mine: true, time: '昨天 18:23' },
  ] },
  { id: '4', name: '一颗橙子', color: '#eee8f5', unread: 0, time: '星期五', messages: [
    { id: 1, text: '谢谢你的推荐，那家饭堂窗口真的好吃！', mine: false, time: '星期五 12:30' },
  ] },
])

function open(id: string) {
  const chat = chats.value.find(item => item.id === id)
  if (chat) chat.unread = 0
}

function send(id: string, value: string): boolean {
  const chat = chats.value.find(item => item.id === id)
  const text = value.trim()
  if (!chat || !text || text.length > 500) return false
  const time = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
  chat.messages.push({ id: chat.messages.length + 1, text, mine: true, time })
  chat.time = time
  chats.value = [chat, ...chats.value.filter(item => item.id !== id)]
  return true
}

export function useDemoChats() { return { chats, open, send } }
