<script setup lang="ts">
import { onMounted, onUnmounted, shallowRef } from 'vue'
import { request, ApiError, message } from './api'
import { pages, type View } from './navigation'
import AdminShell from './components/AdminShell.vue'
import LoginForm from './components/LoginForm.vue'
import AuditView from './views/AuditView.vue'
import ContentView from './views/ContentView.vue'
import ReportView from './views/ReportView.vue'
import UserView from './views/UserView.vue'
import CategoryView from './views/CategoryView.vue'
import FeedbackView from './views/FeedbackView.vue'
import AssistantView from './views/AssistantView.vue'

const username = shallowRef<string | null>(null)
const ready = shallowRef(false)
const error = shallowRef('')
const busy = shallowRef(false)
const view = shallowRef<View>('reports')
const initialKeyword = shallowRef('')
function navigate(key: View) { initialKeyword.value = ''; view.value = key; window.location.hash = key }
function syncHash() {
  const hash = window.location.hash.slice(1)
  if (hash !== view.value && Object.hasOwn(pages, hash)) {
    initialKeyword.value = ''
    view.value = hash as View
  }
}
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
  <AdminShell v-else :username="username" :view="view" :busy="busy" @navigate="navigate" @logout="logout">
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <AuditView v-if="view === 'audits'" />
    <ReportView v-else-if="view === 'reports'" @post="openPost" />
    <UserView v-else-if="view === 'users'" />
    <CategoryView v-else-if="view === 'categories'" />
    <FeedbackView v-else-if="view === 'feedback'" />
    <AssistantView v-else-if="view === 'assistant'" />
    <ContentView v-else :key="view" :kind="view" :initial-keyword="initialKeyword" @post="openPost" />
  </AdminShell>
</template>
