<script setup lang="ts">
import { onMounted, shallowRef } from 'vue'
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { request, message } from '../api'
interface Settings { aliyunEnabled: boolean; bailianEnabled: boolean; aliyunConfigured: boolean; bailianConfigured: boolean }
const settings = shallowRef<Settings | null>(null)
const aliyun = shallowRef(false)
const bailian = shallowRef(false)
const loading = shallowRef(false)
const saving = shallowRef(false)
const error = shallowRef('')
async function load() {
  loading.value = true; error.value = ''
  try {
    const result = await request<Settings>('/audits/settings')
    if (!result || [result.aliyunEnabled, result.bailianEnabled, result.aliyunConfigured, result.bailianConfigured].some(value => typeof value !== 'boolean')) throw new Error('审核配置响应无效')
    settings.value = result; aliyun.value = result.aliyunEnabled; bailian.value = result.bailianEnabled
  } catch (failure) { error.value = message(failure) }
  finally { loading.value = false }
}
async function save() {
  if (!settings.value || saving.value) return
  saving.value = true; error.value = ''
  try {
    await request('/audits/settings', 'PUT', { aliyunEnabled: aliyun.value, bailianEnabled: bailian.value })
    settings.value = { ...settings.value, aliyunEnabled: aliyun.value, bailianEnabled: bailian.value }
    ElMessage.success('审核配置已保存')
  } catch (failure) { error.value = message(failure) }
  finally { saving.value = false }
}
onMounted(load)
</script>
<template>
  <section class="settings-card" aria-labelledby="settings-title">
    <div class="settings-heading"><div><h2 id="settings-title">自动审核配置</h2><p>选择自动检查服务，保存后对新开始的审核生效。</p></div>
      <el-button type="primary" :loading="saving" :disabled="loading || !settings" @click="save">保存审核配置</el-button>
    </div>
    <fieldset class="audit-settings" :disabled="loading || saving || !settings">
      <legend class="sr-only">自动审核服务开关</legend>
      <label class="service-option" for="aliyun-audit-enabled">
        <span class="service-copy"><strong>阿里内容审核</strong><span>文字与图片安全检查</span><small v-if="settings" :class="{ warning: !settings.aliyunConfigured }">{{ settings.aliyunConfigured ? '服务端已配置' : '服务端未配置，开启后转人工' }}</small></span>
        <input id="aliyun-audit-enabled" v-model="aliyun" type="checkbox" role="switch" :aria-checked="aliyun" />
      </label>
      <label class="service-option" for="bailian-audit-enabled">
        <span class="service-copy"><strong>百炼模型审核</strong><span>内容语义与图文综合检查</span><small v-if="settings" :class="{ warning: !settings.bailianConfigured }">{{ settings.bailianConfigured ? '服务端已配置' : '服务端未配置，开启后转人工' }}</small></span>
        <input id="bailian-audit-enabled" v-model="bailian" type="checkbox" role="switch" :aria-checked="bailian" />
      </label>
    </fieldset>
    <p v-if="loading" role="status">正在加载审核配置…</p>
    <div v-if="error" class="error" role="alert">{{ error }} <el-button v-if="!settings" @click="load">重新加载审核配置</el-button></div>
  </section>
</template>
<style scoped>
.settings-card { padding: 24px; border: 1px solid #e3e5ea; border-radius: 10px; background: #fff; }
.settings-heading { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 20px; }
h2 { margin: 0; font-size: 16px; font-weight: 650; }
p { margin: 6px 0 0; color: #536581; font-size: 13px; }
.audit-settings { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; margin: 0; padding: 0; border: 0; min-width: 0; }
.service-option { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 18px; border: 1px solid #e3e5ea; border-radius: 8px; background: #fafbfc; cursor: pointer; }
.service-copy { display: grid; gap: 5px; min-width: 0; }
.service-copy strong { font-size: 14px; font-weight: 600; }
.service-copy span, small { color: #536581; font-size: 12px; }
small.warning { color: #946017; }
input { appearance: none; position: relative; flex: none; width: 40px; height: 24px; margin: 0; border-radius: 20px; background: #87909e; cursor: pointer; }
input::after { content: ''; position: absolute; width: 18px; height: 18px; top: 3px; left: 3px; border-radius: 50%; background: white; transition: transform .15s; }
input:checked { background: #174fb6; }
input:checked::after { transform: translateX(16px); }
input:disabled { opacity: .5; cursor: default; }
.sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
@media (max-width: 800px) { .settings-card { padding: 18px; } .audit-settings { grid-template-columns: 1fr; } .settings-heading { align-items: flex-start; flex-wrap: wrap; } }
</style>
