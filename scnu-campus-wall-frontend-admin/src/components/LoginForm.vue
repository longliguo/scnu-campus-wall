<script setup lang="ts">
import { shallowRef } from 'vue'
import { login, message } from '../api'
import WallIcon from './WallIcon.vue'

defineProps<{ initialError: string }>()
const emit = defineEmits<{ loggedIn: [username: string] }>()
const username = shallowRef('')
const password = shallowRef('')
const showPassword = shallowRef(false)
const busy = shallowRef(false)
const error = shallowRef('')
async function submit() {
  if (busy.value) return
  showPassword.value = false
  busy.value = true
  error.value = ''
  try { const admin = await login(username.value.trim(), password.value); password.value = ''; emit('loggedIn', admin.username) }
  catch (failure) { error.value = message(failure) }
  finally { busy.value = false }
}
</script>

<template>
  <main class="login-page">
    <section class="login-card" aria-labelledby="login-title">
      <header class="login-campus">
        <img src="../assets/envelope.svg" alt="" width="56" height="56" />
        <p>南海华师校园墙</p>
      </header>
      <form :aria-busy="busy" @submit.prevent="submit">
        <h1 id="login-title">管理端登录</h1>
        <div class="field">
          <label for="admin-username">管理员账号</label>
          <el-input id="admin-username" v-model="username" name="username" autocomplete="username"
            placeholder="请输入管理员账号" required maxlength="64" :disabled="busy">
            <template #prefix><WallIcon name="user" /></template>
          </el-input>
        </div>
        <div class="field">
          <label for="admin-password">密码</label>
          <el-input id="admin-password" v-model="password" name="password" :type="showPassword ? 'text' : 'password'"
            autocomplete="current-password" placeholder="请输入密码" required :disabled="busy">
            <template #prefix><WallIcon name="lock" /></template>
            <template #suffix>
              <button type="button" class="icon-button" :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                :disabled="busy" @mousedown.prevent @click="showPassword = !showPassword">
                <WallIcon :name="showPassword ? 'eyeOff' : 'eye'" />
              </button>
            </template>
          </el-input>
        </div>
        <div class="feedback">
          <p v-if="!busy && (error || initialError)" class="error" role="alert">{{ error || initialError }}</p>
        </div>
        <el-button type="primary" class="login-submit" native-type="submit" :loading="busy" :disabled="busy">
          {{ busy ? '正在登录…' : '登录' }}
        </el-button>
      </form>
    </section>
  </main>
</template>

<style scoped>
.login-page {
  min-height: 100vh; min-height: 100dvh; display: grid; place-content: center;
  grid-template-columns: minmax(0, clamp(820px, 130svh, 1100px)); padding: 4vh 5vw;
  background: linear-gradient(130deg, #edf7ff, #f7fafc 50%, #fdf6f4);
}
.login-card {
  display: grid; grid-template-columns: 52% minmax(0, 1fr); min-height: clamp(476px, 72svh, 650px);
  background: white; border-radius: 24px; overflow: hidden; box-shadow: 0 18px 60px #28496914, 0 3px 12px #28496908;
}
.login-campus {
  position: relative; isolation: isolate; display: flex; align-items: flex-start; gap: 12px;
  padding: clamp(28px, 3.3vw, 46px); color: #173955;
}
/* 插画只在品牌区绘制，表单和错误提示始终独占白底。 */
.login-campus::before, .login-campus::after, form::before {
  content: ''; position: absolute; z-index: -1; pointer-events: none;
}
.login-campus::before {
  inset: 0;
  --pets: url('../assets/lake-pets.webp');
  background: linear-gradient(white, #fffc 9%, transparent 29%), var(--pets), url('../assets/lake.webp') #edf7fc;
  background-position: center 66%;
  background-size: cover;
  background-repeat: no-repeat;
  mask-image: linear-gradient(to left, transparent, black 16%);
}
.login-campus::after {
  top: 14%; right: 4%; width: 39%; aspect-ratio: 224 / 125;
  background: url('../assets/flight.svg') center / contain no-repeat;
}
.login-campus p { margin: 0; line-height: 56px; font-size: clamp(22px, 2.1vw, 28px); font-weight: 700; }
form {
  position: relative; isolation: isolate; width: min(76%, 368px); margin: auto; padding-block: 48px;
  display: grid; grid-template-columns: minmax(0, 1fr);
}
form::before {
  top: 27px; right: 6px; width: min(31%, 114px); height: 74px; opacity: .48; transform: rotate(-10deg);
  background: url('../assets/stamp.svg') center / contain no-repeat;
}
h1 { font-size: 29px; color: #193651; margin-bottom: 38px; }
.field { display: grid; gap: 9px; }
.field + .field { margin-top: 22px; }
label { font-size: 15px; font-weight: 600; color: #293f56; }
.el-input { font-size: 16px; --el-input-border-radius: 11px; }
.el-input :deep(.el-input__wrapper) { min-height: 50px; padding: 0 14px; }
.el-input :deep(.el-input__wrapper.is-focus) { box-shadow: inset 0 0 0 1.5px var(--el-color-primary), 0 0 0 3px #e7f3ff; }
.el-input :deep(.el-input__inner) { height: 48px; caret-color: var(--el-color-primary); }
.el-input :deep(.el-input__inner::-ms-reveal) { display: none; }
.wall-icon { color: #526e87; }
.icon-button { margin-right: -8px; width: 44px; height: 44px; }
.icon-button:is(:hover, :focus-visible) .wall-icon { color: var(--el-color-primary); }
.feedback { min-height: 38px; display: grid; align-items: center; }
.error { margin: 6px 0; font-size: 14px; }
.login-submit { height: 50px; border-radius: 11px; font-size: 17px; font-weight: 600; }
@media (max-width: 800px) {
  .login-page { grid-template-columns: minmax(0, 470px); padding: 20px; }
  .login-card { grid-template-columns: minmax(0, 1fr); min-height: 0; border-radius: 20px; }
  .login-campus { align-items: center; justify-content: center; gap: 8px; padding: 24px 0 calc(25% + 6px); }
  .login-campus img { width: 43px; height: 43px; }
  .login-campus p { line-height: 1.4; font-size: 22px; }
  .login-campus::before {
    background: var(--pets) 19% 88% / 48% auto no-repeat, url('../assets/campus.webp') center bottom / 100% auto no-repeat;
    mask-image: linear-gradient(to top, transparent, black 7% 33%, transparent 49%);
  }
  .login-campus::after, form::before { display: none; }
  form { width: 100%; padding: 18px clamp(22px, 7vw, 42px) 32px; }
  h1 { font-size: 23px; margin-bottom: 24px; }
  .field + .field { margin-top: 18px; }
}
@media (max-height: 560px) {
  .login-page { padding-block: 14px; }
  .login-card { min-height: min(88svh, 460px); }
  .login-campus::before { background-position: center 90%; }
  .login-campus::after, form::before { display: none; }
  .login-campus, form { padding-block: 14px; }
  h1 { margin-bottom: 14px; }
  .field + .field { margin-top: 12px; }
}
@media (max-width: 800px) and (max-height: 560px) {
  .login-campus::before { display: none; }
}
</style>
