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
  <fieldset class="audit-settings" :disabled="loading || saving || !settings">
    <legend>自动审核配置</legend>
    <p>关闭会跳过对应检查；所有内容仍需人工批准。保存后对新开始的审核生效。</p>
    <label><input id="aliyun-audit-enabled" v-model="aliyun" type="checkbox" />阿里内容审核（文字、图片） <span v-if="settings">{{ settings.aliyunConfigured ? '服务端已配置' : '服务端未配置，开启后转人工' }}</span></label>
    <label><input id="bailian-audit-enabled" v-model="bailian" type="checkbox" />百炼模型审核 <span v-if="settings">{{ settings.bailianConfigured ? '服务端已配置' : '服务端未配置，开启后转人工' }}</span></label>
    <el-button :loading="saving" @click="save">保存审核配置</el-button>
  </fieldset>
  <p v-if="loading" role="status">正在加载审核配置…</p>
  <div v-if="error" role="alert">{{ error }} <el-button v-if="!settings" @click="load">重新加载审核配置</el-button></div>
</template>
<style scoped>
.audit-settings { margin: 0 0 20px; padding: 16px; border: 1px solid #dcdfe6; border-radius: 8px; }
.audit-settings p, .audit-settings span { color: #606266; font-size: 14px; }
.audit-settings label { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; min-height: 44px; }
.audit-settings input { width: 18px; height: 18px; }
</style>
