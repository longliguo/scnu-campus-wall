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
    <p class="muted">{{ item.authorId }} · {{ date(item.createdAt) }}</p>
    <p class="full-content">{{ item.text }}</p>
    <div class="images"><a v-for="url in item.images" :key="url" :href="url" target="_blank" rel="noopener noreferrer"><img :src="url" alt="待审核图片，点击查看原图" /></a></div>
    <p v-if="item.reason" class="full-content">{{ item.reason }}</p>
    <label v-if="item.status === 'PENDING'" for="audit-reason">处理原因（拒绝时必填）</label>
    <el-input v-if="item.status === 'PENDING'" id="audit-reason" v-model="reason" name="auditReason" type="textarea" maxlength="200" show-word-limit :disabled="busy" />
    <p v-if="validation || error" class="error" role="alert">{{ validation || error }}</p>
    <div class="dialog-actions"><el-button :disabled="busy" @click="emit('close')">关闭</el-button><el-button v-if="item.status === 'PENDING'" type="danger" :disabled="busy" @click="submit(false)">拒绝</el-button><el-button v-if="item.status === 'PENDING'" type="primary" :loading="busy" @click="submit(true)">通过</el-button></div>
  </el-drawer>
</template>
