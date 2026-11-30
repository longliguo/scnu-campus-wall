<script setup lang="ts">
import { computed, onMounted, onUnmounted, shallowRef } from 'vue'
import { request, ApiError, message } from './api'
import LoginForm from './components/LoginForm.vue'
import ContentView from './views/ContentView.vue'
import ReportView from './views/ReportView.vue'
import UserView from './views/UserView.vue'
const tabs = [{ key: 'reports', label: '举报处理' }, { key: 'posts', label: '帖子管理' }, { key: 'comments', label: '评论管理' }, { key: 'users', label: '用户管理' }] as const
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
    <aside class="sidebar"><div class="brand"><span class="brand-mark">华</span><div>南海华师校园墙<small>管理端</small></div></div><nav aria-label="管理功能"><button v-for="tab in tabs" :key="tab.key" :aria-current="view === tab.key ? 'page' : undefined" :class="{ active: view === tab.key }" @click="navigate(tab.key)">{{ tab.label }}</button></nav><p class="sidebar-note">社区管理</p></aside>
    <div class="workspace"><header class="topbar"><span>校园墙管理</span><div><span class="admin-name">{{ username }} · 超级管理员</span><button :disabled="busy" @click="logout">{{ busy ? '正在退出…' : '退出登录' }}</button></div></header>
      <main class="page-content"><h1>{{ title }}</h1><p class="page-description">{{ view === 'reports' ? '查看举报，核实后作出处理。' : view === 'users' ? '管理用户的封禁状态。' : '查看社区内容，删除违规帖子和评论。' }}</p><p v-if="error" class="error" role="alert">{{ error }}</p>
        <ReportView v-if="view === 'reports'" @post="openPost" /><UserView v-else-if="view === 'users'" /><ContentView v-else :key="view" :kind="view" :initial-keyword="initialKeyword" @post="openPost" />
      </main>
    </div>
  </div>
</template>
