<script setup lang="ts">
import { shallowRef } from 'vue'
import { login, message } from '../api'
defineProps<{ initialError: string }>()
const emit = defineEmits<{ loggedIn: [username: string] }>()
const username = shallowRef('')
const password = shallowRef('')
const busy = shallowRef(false)
const error = shallowRef('')
async function submit() {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try { const admin = await login(username.value.trim(), password.value); password.value = ''; emit('loggedIn', admin.username) }
  catch (failure) { error.value = message(failure) }
  finally { busy.value = false }
}
</script>

<template>
  <main class="login-page">
    <section class="login-card">
      <p class="login-brand">南海华师校园墙</p>
      <h1>管理端登录</h1>
      <form @submit.prevent="submit">
        <label for="admin-username">管理员账号</label>
        <el-input id="admin-username" v-model="username" name="username" autocomplete="username" required maxlength="64" :disabled="busy" />
        <label for="admin-password">密码</label>
        <el-input id="admin-password" v-model="password" name="password" type="password" autocomplete="current-password" required :disabled="busy" />
        <p v-if="error || initialError" class="error" role="alert">{{ error || initialError }}</p>
        <el-button type="primary" class="login-submit" native-type="submit" :disabled="busy">{{ busy ? '正在登录…' : '登录' }}</el-button>
      </form>
    </section>
  </main>
</template>
