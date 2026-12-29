<script setup lang="ts">
import { computed, onMounted, onUnmounted, shallowRef } from 'vue'
import { request, ApiError, message } from './api'
import LoginForm from './components/LoginForm.vue'
import AuditView from './views/AuditView.vue'
import ContentView from './views/ContentView.vue'
import ReportView from './views/ReportView.vue'
import UserView from './views/UserView.vue'
import CategoryView from './views/CategoryView.vue'
import FeedbackView from './views/FeedbackView.vue'
import AssistantView from './views/AssistantView.vue'
const tabs = [{ key: 'audits', label: '内容审核', icon: 'M9 12l2 2 4-4M4 4h16v16H4z' }, { key: 'reports', label: '举报处理', icon: 'M12 9v4m0 4h.01M5 3h14v18l-7-4-7 4z' }, { key: 'posts', label: '帖子管理', icon: 'M4 4h16v16H4zM8 8h8M8 12h8M8 16h5' }, { key: 'comments', label: '评论管理', icon: 'M4 4h16v12H9l-5 4zM8 8h8M8 12h5' }, { key: 'users', label: '用户管理', icon: 'M16 21v-2a4 4 0 0 0-8 0v2M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8' }, { key: 'categories', label: '分类管理', icon: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z' }, { key: 'feedback', label: '反馈管理', icon: 'M4 4h16v13H9l-5 4zM8 8h8M8 12h5' }, { key: 'assistant', label: '校园墙助手', icon: 'M4 5h16v13H9l-5 3zM8 10h8M8 14h4' }] as const
type View = typeof tabs[number]['key']
const username = shallowRef<string | null>(null)
const ready = shallowRef(false)
const error = shallowRef('')
const busy = shallowRef(false)
const view = shallowRef<View>('reports')
const initialKeyword = shallowRef('')
const title = computed(() => tabs.find(tab => tab.key === view.value)!.label)
function navigate(key: View) { initialKeyword.value = ''; view.value = key; window.location.hash = key }
function syncHash() { const key = window.location.hash.slice(1); const tab = tabs.find(item => item.key === key); if (tab) view.value = tab.key }
function openPost(id: string) { initialKeyword.value = id; view.value = 'posts'; window.location.hash = 'posts' }
function expired() { if (username.value) error.value = '登录已失效，请重新登录'; username.value = null }
function loggedIn(name: string) { username.value = name; error.value = '' }
async function logout() {
  if (busy.value) return
  busy.value = true
  try { await request('/logout', 'POST'); username.value = null; error.value = '' }
  catch (failure) { error.value = message(failure) }
  finally { busy.value = false }
}
onMounted(async () => {
  syncHash(); window.addEventListener('hashchange', syncHash); window.addEventListener('admin-session-expired', expired)
  try { username.value = (await request<{ username: string }>('/me')).username }
  catch (failure) { if (!(failure instanceof ApiError && failure.status === 401)) error.value = message(failure) }
  finally { ready.value = true }
})
onUnmounted(() => { window.removeEventListener('hashchange', syncHash); window.removeEventListener('admin-session-expired', expired) })
</script>

<template>
  <main v-if="!ready" class="starting" role="status">正在加载管理端…</main>
  <LoginForm v-else-if="!username" :initial-error="error" @logged-in="loggedIn" />
  <div v-else class="app-shell">
    <aside class="sidebar"><div class="brand"><span class="brand-mark">华</span><div>南海华师校园墙</div></div><nav aria-label="管理功能"><el-button v-for="tab in tabs" :key="tab.key" :aria-current="view === tab.key ? 'page' : undefined" :class="{ active: view === tab.key }" @click="navigate(tab.key)"><svg viewBox="0 0 24 24" aria-hidden="true"><path :d="tab.icon" /></svg><span>{{ tab.label }}</span></el-button></nav></aside>
    <div class="workspace"><header class="topbar"><span class="breadcrumb"><strong>{{ title }}</strong></span><div><span class="admin-name">{{ username }} · 超级管理员</span><el-button :disabled="busy" @click="logout">{{ busy ? '正在退出…' : '退出登录' }}</el-button></div></header>
      <main class="page-content"><h1>{{ title }}</h1><p class="page-description">{{ view === 'assistant' ? '管理消息列表中固定置顶的 AI 问答服务。' : view === 'audits' ? '核实新提交的内容，通过后才会公开。' : view === 'reports' ? '查看举报，核实后作出处理。' : view === 'users' ? '管理用户的封禁状态。' : view === 'categories' ? '维护分类名称、顺序和用户发布资格。' : view === 'feedback' ? '查看用户反馈并记录处理结果。' : '查看社区内容，删除违规帖子和评论。' }}</p><p v-if="error" class="error" role="alert">{{ error }}</p>
        <AuditView v-if="view === 'audits'" /><ReportView v-else-if="view === 'reports'" @post="openPost" /><UserView v-else-if="view === 'users'" /><CategoryView v-else-if="view === 'categories'" /><FeedbackView v-else-if="view === 'feedback'" /><AssistantView v-else-if="view === 'assistant'" /><ContentView v-else :key="view" :kind="view" :initial-keyword="initialKeyword" @post="openPost" />
      </main>
    </div>
  </div>
</template>
