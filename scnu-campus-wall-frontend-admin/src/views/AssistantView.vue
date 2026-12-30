<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { message, request } from '../api'

interface Settings { enabled: boolean; endpoint: string; configured: boolean }
const form = ref<Settings>()
const key = ref('')
const savedEndpoint = ref('')
const busy = ref(false)
const error = ref('')
const notice = ref('')

function validateEndpoint(event: Event) {
  const input = event.target as HTMLInputElement
  const value = input.value.trim()
  const authority = /^https?:\/\/([^/?#@\s\\]+)\//i.exec(value)?.[1]
  let valid = false
  try {
    const url = new URL(value)
    valid = !!authority && !authority.endsWith(':') && url.port !== '0'
      && !/[?#\s\\]/.test(value) && value.endsWith('/v1/chat/completions')
  } catch {
    // URL 构造器会拒绝非法主机和超过 65535 的端口。
  }
  input.setCustomValidity(!value || valid ? '' : '请检查主机和端口，地址须以 /v1/chat/completions 结尾')
}

async function run(action: 'load' | 'save' | 'test') {
  if (busy.value) return
  busy.value = true
  notice.value = error.value = ''
  try {
    if (action === 'load') {
      form.value = await request<Settings>('/assistant')
      savedEndpoint.value = form.value.endpoint
    } else if (action === 'save' && form.value) {
      const { enabled, endpoint } = form.value
      await request('/assistant', 'PUT', { enabled, endpoint, apiKey: key.value })
      key.value = ''
      savedEndpoint.value = endpoint
      form.value.configured = true
      notice.value = '配置已保存'
    } else if (action === 'test' && window.confirm('将向已保存的服务发送一条测试问题，可能产生费用。继续吗？')) {
      await request('/assistant/test', 'POST')
      notice.value = '连接成功，已收到完整回答'
    }
  } catch (failure) { error.value = message(failure) }
  finally { busy.value = false }
}
onMounted(() => run('load'))
</script>

<template>
  <div class="page-heading"><h1>校园墙助手</h1></div>
  <section class="assistant-card panel">
    <form v-if="form" @submit.prevent="run('save')">
      <fieldset :disabled="busy">
        <label class="toggle"><input v-model="form.enabled" type="checkbox">启用校园墙助手</label>
        <label>接口地址<input v-model.trim="form.endpoint" type="url" required maxlength="512" placeholder="https://…/v1/chat/completions"
          @input="validateEndpoint"><small>仅本地联调允许 HTTP，其他环境请使用 HTTPS。</small></label>
        <label>API Key<input v-model.trim="key" type="password" autocomplete="new-password" maxlength="1024"
          :required="!form.configured || form.endpoint !== savedEndpoint" :placeholder="form.configured && form.endpoint === savedEndpoint ? '已配置，留空保留原密钥' : '请输入该服务的密钥'"></label>
        <div><el-button type="primary" native-type="submit" :disabled="busy">保存配置</el-button>
          <el-button :disabled="busy || !form.configured" @click="run('test')">测试已保存的连接</el-button></div>
      </fieldset>
    </form>
    <p v-if="busy" role="status">处理中…</p><p v-if="notice" role="status">{{ notice }}</p>
    <p v-if="error" role="alert" class="error">{{ error }} <el-button v-if="!form" @click="run('load')">重试</el-button></p>
  </section>
</template>

<style scoped>
.assistant-card { max-width: 760px; padding: clamp(16px, 3vw, 32px); }
fieldset > div { display: flex; gap: 10px; flex-wrap: wrap; }
fieldset .el-button { margin: 0; min-height: 38px; }
fieldset, label { display: grid; gap: 18px; min-width: 0; padding: 0; border: 0; }
label { gap: 8px; font-size: 14px; }
.toggle { display: flex; align-items: center; font-weight: 600; }
input:not([type=checkbox]) { width: 100%; min-width: 0; border: 1px solid var(--el-border-color); border-radius: 9px; padding: 10px; font: inherit; }
input[type=checkbox] { width: 18px; height: 18px; margin: 0; }
[role=status] { color: #126c56; }
</style>
