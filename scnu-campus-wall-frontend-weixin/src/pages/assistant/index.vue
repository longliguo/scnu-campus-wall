<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { askAssistant, assistantHistory, type Turn } from '../../api/assistant'
import { session } from '../../api/client'
import { requireSession } from '../../ui'
import { chatTime } from '../../composables/useChats'
import SkyPage from '../../components/SkyPage.vue'
import { useMyAvatar } from '../../composables/useMyAvatar'
import Avatar from '../../components/Avatar.vue'
import AssistantAvatar from '../../components/AssistantAvatar.vue'

const myAvatar = useMyAvatar()
const turns = ref<Turn[]>([])
const welcome = ref('')
const draft = ref('')
const error = ref('')
const busy = ref(false)
const ready = ref(false)
const scroll = ref(0)
const owner = session.value
function showMessageTime(current: number, previous?: number) {
  return previous === undefined || current - previous >= 5 * 60 * 1000
}
watch(session, () => { turns.value = []; ready.value = false; draft.value = ''; uni.navigateBack() })
async function bottom() { await nextTick(); scroll.value += 100000 }
async function load() {
  if (!requireSession()) return
  error.value = ''
  try {
    const data = await assistantHistory()
    if (session.value !== owner) return
    welcome.value = data.welcome
    turns.value = data.turns
    ready.value = true
    void bottom()
  } catch { error.value = '无法加载会话，请重试' }
}
onLoad(load)
async function send() {
  const question = draft.value.trim()
  if (!question || busy.value || !ready.value || owner !== session.value) return
  busy.value = true
  error.value = draft.value = ''
  turns.value.push({ question, answer: '', time: Date.now() })
  const turn = turns.value[turns.value.length - 1]
  void bottom()
  try {
    await askAssistant(question, text => { turn.answer += text; void bottom() })
    turns.value = turns.value.slice(-20)
  } catch (reason) {
    if (owner !== session.value) return
    turns.value.pop()
    draft.value = question
    error.value = reason instanceof Error && !(reason instanceof TypeError) ? reason.message : '连接失败，请重试'
  } finally { busy.value = false }
}
</script>

<template>
  <SkyPage title="校园墙助手" dialogue>
    <view class="assistant-page">
      <scroll-view scroll-y class="thread" :scroll-top="scroll">
        <view class="note">AI 生成内容仅供参考，请勿发送个人敏感信息</view>
        <view v-if="!ready && !error" class="sky-end" role="status">正在加载会话…</view>
        <view v-if="!ready && error" class="assistant-retry">
          <image class="helper" src="/static/wall/mascot/helper.svg" mode="aspectFit" aria-hidden="true" />
          <text class="retry-label">暂时无法加载会话</text><text>点击下方提示重试</text>
        </view>
        <view v-if="welcome" class="message-row"><AssistantAvatar /><text class="bubble" selectable>{{ welcome }}</text></view>
        <view v-for="(turn, index) in turns" :key="index">
          <text v-if="showMessageTime(turn.time, turns[index - 1]?.time)" class="message-time">{{ chatTime(new Date(turn.time).toISOString()) }}</text>
          <view class="message-row mine"><Avatar class="chat-avatar" name="我" :path="myAvatar" /><text class="bubble question" selectable>{{ turn.question }}</text></view>
          <view class="message-row"><AssistantAvatar /><text class="bubble answer" selectable>{{ turn.answer || '正在思考…' }}</text></view>
        </view>
      </scroll-view>
      <view v-if="error" class="failure" role="alert" @tap="!ready && load()">{{ error }}{{ !ready ? ' · 点击重试' : '' }}</view>
      <view class="compose">
        <input v-model="draft" class="message-input" :maxlength="2000" :disabled="busy || !ready" placeholder="向校园墙助手提问" confirm-type="send" aria-label="助手消息内容" @confirm="send" @focus="bottom" />
        <button class="send-button" :disabled="busy || !ready || !draft.trim()" @tap="send">{{ busy ? '回答中' : '发送' }}</button>
      </view>
    </view>
  </SkyPage>
</template>

<style scoped src="../dialogue.css"></style>
<style scoped>
.assistant-retry { display: flex; flex-direction: column; align-items: center; gap: 10px; padding-top: 11vh; color: #536e8a; font-size: 14px; }
.helper { width: 156px; height: 114px; }
.retry-label { color: #1d3049; font-size: 17px; font-weight: 700; }
.note, .failure { padding: 14px 12px; color: #4e6986; text-align: center; font-size: 12px; line-height: 1.6; }
.failure { color: #ac3929; background: #fff2ee; }
</style>
