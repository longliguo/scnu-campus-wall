<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, shallowRef, useTemplateRef, watch } from 'vue'
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { pages, type View } from '../navigation'
import PageTabs from './PageTabs.vue'
import WallIcon from './WallIcon.vue'

const props = defineProps<{ view: View; username: string; busy: boolean }>()
const emit = defineEmits<{ navigate: [view: View]; logout: [] }>()
const nav = useTemplateRef<HTMLElement>('nav')
const workspace = useTemplateRef<HTMLElement>('workspace')
const mobileToggle = useTemplateRef<HTMLButtonElement>('mobileToggle')
const accountToggle = useTemplateRef<HTMLButtonElement>('accountToggle')
const mobileScreen = window.matchMedia('(max-width: 800px)')
const collapsed = shallowRef(false)
const showNav = shallowRef(false)
const showAccount = shallowRef(false)
const fullscreen = shallowRef(false)
const canFullscreen = document.fullscreenEnabled

function fullscreenChanged() { fullscreen.value = !!document.fullscreenElement }
async function toggleFullscreen() {
  try {
    if (document.fullscreenElement) await document.exitFullscreen()
    else await document.documentElement.requestFullscreen()
  } catch { ElMessage.error('浏览器未能切换全屏，请重试') }
}
function closeAccount(event: FocusEvent) {
  if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) showAccount.value = false
}
function navigate(key: View) {
  if (showNav.value) toggleMobileNav()
  emit('navigate', key)
}
function revealActive() {
  nav.value?.querySelector('[aria-current="page"]')?.scrollIntoView({ block: 'nearest' })
}
watch(() => props.view, () => {
  showNav.value = false
  workspace.value?.scrollTo(0, 0)
  revealActive()
}, { flush: 'post' })
function toggleMobileNav() {
  showNav.value = !showNav.value
  if (showNav.value) nextTick(() => nav.value?.querySelector<HTMLButtonElement>('[aria-current]')?.focus())
  else mobileToggle.value?.focus()
}
function closeNavOnDesktop(event: MediaQueryListEvent) {
  if (!event.matches) showNav.value = false
}
onMounted(() => {
  fullscreenChanged()
  document.addEventListener('fullscreenchange', fullscreenChanged)
  mobileScreen.addEventListener('change', closeNavOnDesktop)
  revealActive()
})
onUnmounted(() => {
  document.removeEventListener('fullscreenchange', fullscreenChanged)
  mobileScreen.removeEventListener('change', closeNavOnDesktop)
})
</script>

<template>
  <div class="app-shell" :class="{ collapsed }" @keydown.esc="showNav && toggleMobileNav()">
    <header class="topbar">
      <div class="brand">
        <button ref="mobileToggle" class="mobile-nav-toggle icon-button" :aria-label="showNav ? '关闭菜单' : '打开菜单'"
          aria-controls="admin-menu" :aria-expanded="showNav" @click="toggleMobileNav"><WallIcon name="fold" /></button>
        <img src="../assets/envelope.svg" alt="" />
        <div>南海华师校园墙<small>管理后台</small></div>
      </div>
      <PageTabs :inert="showNav" :view="view" @navigate="navigate" />
      <div class="admin-tools" :inert="showNav">
        <button v-if="canFullscreen" class="icon-button fullscreen" :aria-label="fullscreen ? '退出全屏' : '全屏'" @click="toggleFullscreen">
          <WallIcon :name="fullscreen ? 'exitFullscreen' : 'fullscreen'" />
        </button>
        <div class="account" @focusout="closeAccount" @keydown.esc="showAccount = false; accountToggle?.focus()">
          <button ref="accountToggle" class="admin-name" :aria-expanded="showAccount" :aria-label="'管理员菜单，' + username" @click="showAccount = !showAccount">
            <img src="../assets/avatar.png" alt="" /><span>{{ username }}</span><WallIcon name="chevron" />
          </button>
          <div v-if="showAccount" class="pop-menu account-menu">
            <strong>{{ username }}</strong><small>超级管理员</small>
            <button :disabled="busy" @click="showAccount = false; emit('logout')"><WallIcon name="logout" />退出登录</button>
          </div>
        </div>
      </div>
    </header>
    <div v-if="showNav" class="mobile-backdrop" aria-hidden="true" @click="toggleMobileNav"></div>
    <aside id="admin-menu" class="sidebar" :class="{ opened: showNav }">
      <nav ref="nav" aria-label="管理功能">
        <el-button v-for="(label, key) in pages" :key="key" :aria-current="view === key ? 'page' : undefined"
          :class="{ active: view === key }" :aria-label="label" :title="collapsed ? label : undefined" @click="navigate(key)">
          <WallIcon :name="key" /><span class="nav-label">{{ label }}</span>
          <WallIcon v-if="view === key" class="nav-plane" name="send" />
        </el-button>
      </nav>
      <div class="nav-footer">
        <button class="logout" :disabled="busy" @click="emit('logout')"><WallIcon name="logout" />{{ busy ? '正在退出…' : '退出登录' }}</button>
        <button class="icon-button fold" :aria-label="collapsed ? '展开导航' : '收起导航'" :aria-expanded="!collapsed" @click="collapsed = !collapsed">
          <WallIcon name="fold" />
        </button>
      </div>
    </aside>
    <main ref="workspace" class="page-content" :inert="showNav">
      <slot />
    </main>
  </div>
</template>

<style scoped>
.app-shell {
  --side: 212px; --top: 88px; --gutter: 21px;
  display: grid; grid-template-columns: var(--side) minmax(0, 1fr); grid-template-rows: var(--top) minmax(0, 1fr);
  height: 100vh; height: 100dvh; background: #f5f6f8;
}
.topbar {
  grid-column: 1 / -1; display: grid; grid-template-columns: var(--side) minmax(0, 1fr) auto;
  align-items: center; position: relative; z-index: 3; box-shadow: 0 1px #e0e7ed;
  background: linear-gradient(96deg, #fff, #fafcfd 26%, #eff8fc 59%, #fef9f3 78%, #fff 96%);
}
.brand, .admin-tools, .admin-name, .nav-footer, .logout { display: flex; align-items: center; }
.brand { padding-left: 14px; gap: 8px; font-size: 17px; font-weight: 700; line-height: 1.26; color: #1a3550; white-space: nowrap; }
.brand img { width: 49px; }
.brand small { display: block; font-size: 12.5px; font-weight: 500; margin-top: 5px; letter-spacing: 3.4px; }
.admin-tools { gap: 13px; padding-right: var(--gutter); color: #354e63; }
.fullscreen { width: 36px; }
.fullscreen + .account { padding-left: 17px; }
.fullscreen + .account::before { content: ''; position: absolute; left: 0; top: 9px; height: 22px; width: 1px; background: #dae4ee; }
.account { position: relative; }
.admin-name { gap: 10px; font-size: 15px; font-weight: 600; }
.admin-name img { height: 39px; width: 39px; object-fit: cover; border-radius: 50%; border: 2px solid white; box-shadow: 0 0 0 1px #d3e5f1; }
.admin-name span { max-width: 9em; white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.account-menu { width: min(235px, 85vw); overflow-wrap: anywhere; }
.account-menu strong, .account-menu small { display: block; padding: 4px 12px; }
.account-menu small { padding-bottom: 10px; border-bottom: 1px solid var(--hairline); }
.sidebar {
  display: grid; grid-template-rows: minmax(0, 1fr) auto; grid-template-columns: minmax(0, 1fr);
  position: relative; isolation: isolate; background: white; border-right: 1px solid var(--hairline);
}
.sidebar::before {
  content: ''; grid-area: 1 / 1; z-index: -1; pointer-events: none; opacity: .22;
  background: url('../assets/flight.svg') right bottom calc(var(--side) * 1.15) / 89% auto no-repeat,
    url('../assets/petals.svg') right top / 28% auto no-repeat,
    url('../assets/lake.webp') left 26% bottom 26px / 112% auto no-repeat;
}
nav { grid-area: 1 / 1; min-height: 0; overflow: auto; overscroll-behavior: contain; padding: 18px 15px; }
nav .el-button {
  display: flex; width: 100%; margin: 0; padding: 0 13px 0 15px; height: clamp(44px, 5.7vh, 54px);
  border: 0; border-radius: 12px; background: transparent; color: #334b63; font-size: 16px;
  --icon-paper: #f7fcff; --icon-fill: #c7dfed;
}
nav .el-button + .el-button { margin: 7px 0 0; }
nav .el-button :deep(> span) { display: flex; align-items: center; gap: 13px; min-width: 0; width: 100%; }
nav .wall-icon { height: 24px; width: 24px; color: #49657d; }
.nav-label { overflow: hidden; text-overflow: ellipsis; text-shadow: 0 0 3px white, 0 1px 2px white; }
nav .el-button:hover { color: var(--el-color-primary); background: #f1f6fa; }
nav .el-button.active { position: relative; background: #e8f4ff; font-weight: 650; color: #0668b8; --icon-paper: #f9fcff; --icon-fill: #91cefa; }
nav .el-button.active::before { content: ''; position: absolute; left: 0; height: 22px; width: 4px; border-radius: 0 5px 5px 0; background: #1380d4; }
nav .active .wall-icon { color: var(--el-color-primary); }
nav .nav-plane { width: 19px; margin-left: auto; }
.nav-footer { margin: 0 15px; padding: 16px 8px; justify-content: space-between; border-top: 1px solid var(--hairline); color: #465e77; }
.logout { padding: 0 5px; gap: 12px; height: 42px; font-size: 14px; }
.logout:hover, .admin-name:hover { color: var(--el-color-primary); }
.mobile-nav-toggle, .mobile-backdrop { display: none; }
.page-content { overflow: auto; min-width: 0; padding: 0 var(--gutter) var(--gutter); }
@media (min-width: 801px) {
  .collapsed { --side: 80px; }
  .collapsed :is(.brand div, .nav-label, .nav-plane, .logout), .collapsed .sidebar::before { display: none; }
  .collapsed :is(.brand, .nav-footer), .collapsed nav .el-button :deep(> span) { justify-content: center; }
  .collapsed .brand, .collapsed nav .el-button { padding: 0; }
  .collapsed nav { padding-inline: 10px; }
  .collapsed .fold { transform: scaleX(-1); }
}
@media (max-height: 760px), (max-width: 1150px) {
  .app-shell { --top: 72px; --gutter: 16px; }
  .nav-footer { padding-block: 8px; }
}
@media (max-width: 800px) {
  .app-shell { --gutter: 14px; --top: 114px; grid-template-columns: minmax(0, 1fr); }
  .topbar { grid-template-columns: 1fr auto; grid-template-rows: 60px 54px; }
  .brand { padding-left: 8px; font-size: 15px; gap: 5px; }
  .brand small { letter-spacing: 2px; font-size: 11px; margin-top: 2px; }
  .brand img, .admin-name img { width: 34px; height: 34px; }
  .mobile-nav-toggle { display: inline-flex; }
  .fold, .fullscreen, .fullscreen + .account::before, .admin-name span { display: none; }
  .fullscreen + .account { padding: 0; }
  .admin-name { gap: 4px; }
  .sidebar, .mobile-backdrop { display: none; position: fixed; inset: 60px auto 0 0; width: var(--side); z-index: 5; }
  .sidebar.opened { display: grid; }
  .mobile-backdrop { display: block; width: 100%; background: #1d30443d; z-index: 4; }
  .nav-footer { padding-block: 8px; }
}
</style>
