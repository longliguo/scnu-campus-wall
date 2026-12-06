<script setup lang="ts">
import { shallowRef } from 'vue'
import type { AuditItem } from '../views/AuditView.vue'
import { date } from '../api'
const props = defineProps<{ item: AuditItem; busy: boolean; error: string }>()
const emit = defineEmits<{ close: []; decide: [approved: boolean, reason: string] }>()
const reason = shallowRef('')
const validation = shallowRef('')
function submit(approved: boolean) {
  if (props.busy || props.item.status !== 'PENDING') return
  if (!approved && !reason.value.trim()) { validation.value = '请填写拒绝原因'; return }
  validation.value = ''; emit('decide', approved, reason.value.trim())
}
</script>
<template>
  <el-drawer :model-value="true" title="审核内容" size="600px" :close-on-click-modal="!busy" :close-on-press-escape="!busy" :show-close="!busy" :before-close="(done: () => void) => { if (!busy) { emit('close'); done() } }">
    <div class="audit-meta"><span>提交信息</span><p class="muted">{{ item.authorId }} · {{ date(item.createdAt) }}</p></div>
    <h3>提交内容</h3>
    <p class="full-content">{{ item.text }}</p>
    <div class="images"><a v-for="url in item.images" :key="url" :href="url" target="_blank" rel="noopener noreferrer"><img :src="url" alt="待审核图片，点击查看原图" /></a></div>
    <section v-if="item.reason" class="audit-result"><h3>审核说明</h3><p class="full-content">{{ item.reason }}</p></section>
    <label v-if="item.status === 'PENDING'" for="audit-reason">处理原因（拒绝时必填）</label>
    <el-input v-if="item.status === 'PENDING'" id="audit-reason" v-model="reason" name="auditReason" type="textarea" maxlength="200" show-word-limit :disabled="busy" />
    <p v-if="validation || error" class="error" role="alert">{{ validation || error }}</p>
    <template #footer><div class="dialog-actions"><el-button :disabled="busy" @click="emit('close')">关闭</el-button><el-button v-if="item.status === 'PENDING'" type="danger" :disabled="busy" @click="submit(false)">拒绝</el-button><el-button v-if="item.status === 'PENDING'" type="primary" :loading="busy" @click="submit(true)">通过</el-button></div></template>
  </el-drawer>
</template>

<style scoped>
.audit-meta { padding: 14px 16px; border-radius: 8px; background: #f7f8fa; font-size: 13px; overflow-wrap: anywhere; }
.audit-meta > span { color: #536581; font-size: 12px; }
h3 { margin: 24px 0 12px; font-size: 14px; font-weight: 600; }
.full-content { font-size: 14px; line-height: 1.8; }
.audit-result { margin: 20px 0; padding: 16px; border-left: 3px solid #a66a17; background: #fff9ee; }
.audit-result h3 { margin: 0 0 8px; }
.dialog-actions { margin: 0; }
</style>
