import { imageUrl, request, session, setSession } from './client'

export interface Turn { question: string; answer: string; time: number }
export function assistantHistory(preview = false) {
  return request<{ welcome: string; turns: Turn[] }>('/assistant', 'GET', { preview })
}

export async function askAssistant(question: string, append: (text: string) => void) {
  const owner = session.value
  const url = imageUrl('/api/v1/assistant')
  const header = { Authorization: `Bearer ${owner}`, 'Content-Type': 'application/json' }
  let buffer = ''
  let done = false
  let hasText = false
  let failure = ''
  const interrupted = '回答中断，请重新发送'
  function feed(chunk: string) {
    if (failure) return
    buffer += chunk
    const frames = buffer.split('\n\n')
    buffer = frames.pop() || ''
    for (const frame of frames) {
      const match = /^data: (text|done|failure):(.*)$/.exec(frame)
      if (!match || done) { failure = interrupted; return }
      if (match[1] === 'done') {
        if (match[2] || !hasText) { failure = interrupted; return }
        done = true
        continue
      }
      let text: string
      try { text = decodeURIComponent(match[2].replace(/\+/g, ' ')) }
      catch { failure = interrupted; return }
      if (match[1] === 'failure') { failure = text || interrupted; return }
      if (text.trim()) hasText = true
      if (session.value === owner) append(text)
    }
  }
  function check(status: number) {
    if (status === 401 && session.value === owner) setSession('')
    if (status !== 200) throw new Error('请求失败，请检查登录状态后重试')
  }
  // #ifdef H5
  const response = await fetch(url, { method: 'POST', headers: header, body: JSON.stringify({ question }) })
  check(response.status)
  const reader = response.body!.getReader()
  const decoder = new TextDecoder()
  while (true) {
    const part = await reader.read()
    if (part.done) break
    feed(decoder.decode(part.value))
  }
  // #endif
  // #ifdef MP-WEIXIN
  await new Promise<void>((resolve, reject) => {
    let received = false
    const task = uni.request({ url, method: 'POST', header, data: { question }, enableChunked: true, dataType: 'text', timeout: 120000,
      success(result) {
        try {
          check(result.statusCode)
          if (!received && typeof result.data === 'string') feed(result.data)
          resolve()
        } catch (error) { reject(error) }
      }, fail: () => reject(new Error('连接失败，请稍后重试')),
    }) as UniApp.RequestTask & { onChunkReceived?: (handler: (chunk: { data: ArrayBuffer }) => void) => void }
    task.onChunkReceived?.(({ data }) => {
      received = true
      const bytes = new Uint8Array(data)
      try {
        for (let i = 0; i < bytes.length; i += 4096) feed(String.fromCharCode(...bytes.subarray(i, i + 4096)))
      } catch (error) { reject(error) }
    })
  })
  // #endif
  if (failure || !done || buffer) throw new Error(failure || interrupted)
}
