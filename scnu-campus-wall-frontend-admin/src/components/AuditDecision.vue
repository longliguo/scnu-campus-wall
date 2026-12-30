<script setup lang="ts">
import { shallowRef } from 'vue'
import type { AuditItem } from '../views/AuditView.vue'
import { date } from '../api'
import WallIcon from './WallIcon.vue'

const props = defineProps<{ item: AuditItem; scene: string; busy: boolean; error: string; expanded?: boolean }>()
const emit = defineEmits<{ close: []; decide: [approved: boolean, reason: string] }>()
const reason = defineModel<string>({ required: true })
const validation = shallowRef('')
const sources: Record<string, string> = { ALIYUN: '阿里内容审核', BAILIAN: '百炼模型审核', HISTORY: '历史审核结论', MANUAL: '人工审核' }
const states: Record<string, string> = { WAITING: '待审核', PROCESSING: '审核中', APPROVED: '已通过', REJECTED: '未通过', ERROR: '审核异常' }
function submit(approved: boolean) {
  if (props.busy || props.item.status !== 'PENDING') return
  if (!approved && !reason.value.trim()) { validation.value = '请填写拒绝原因'; return }
  validation.value = ''
  emit('decide', approved, reason.value.trim())
}
</script>

<template>
  <article class="decision" :class="{ expanded }">
    <section class="letter" aria-label="提交内容">
      <div class="author">
        <span class="profile"><WallIcon name="user" /></span>
        <strong>{{ item.authorId }}</strong>
        <el-tag>{{ scene || item.scene }}</el-tag>
        <time><WallIcon name="calendar" />{{ date(item.createdAt) }}</time>
      </div>
      <p v-if="item.text" class="full-content">{{ item.text }}</p>
      <div v-if="item.images.length" class="images">
        <a v-for="(url, i) in item.images" :key="i" :href="url" target="_blank" rel="noopener noreferrer">
          <img :src="url" alt="待审核图片，点击查看原图" />
        </a>
      </div>
      <section v-if="item.reason" class="audit-result">
        <h3>审核说明</h3><p class="full-content">{{ item.reason }}</p>
      </section>
    </section>
    <div class="flow">
      <div><WallIcon name="check" /><span>提交内容<small>{{ new Date(item.createdAt).toLocaleTimeString('zh-CN', { hour12: false }) }}</small></span></div>
      <template v-if="item.status === 'PENDING'">
        <div><WallIcon name="assistant" /><span>自动审核<small>已转人工</small></span></div>
        <div><WallIcon name="clock" /><span>人工审核<small>等待处理</small></span></div>
      </template>
      <div v-else><WallIcon name="detail" /><span>{{ sources[item.source || ''] || '审核状态' }}<small>{{ states[item.status] }}</small></span></div>
    </div>
    <div v-if="item.status === 'PENDING'" class="reason">
      <label :for="expanded ? 'audit-reason' : 'inline-audit-reason'">处理原因 <small>拒绝时必填</small></label>
      <el-input :id="expanded ? 'audit-reason' : 'inline-audit-reason'" v-model="reason" name="auditReason" type="textarea"
        :rows="3" maxlength="200" placeholder="请输入处理原因" show-word-limit resize="none" :disabled="busy" @input="validation = ''" />
      <p v-if="validation || error" class="error" role="alert">{{ validation || error }}</p>
    </div>
    <div v-if="expanded || item.status === 'PENDING'" class="dialog-actions">
      <el-button v-if="expanded" :disabled="busy" @click="emit('close')">关闭</el-button>
      <template v-if="item.status === 'PENDING'">
        <el-button :disabled="busy" @click="submit(false)"><WallIcon name="close" />拒绝</el-button>
        <el-button type="primary" :loading="busy" @click="submit(true)">
          <WallIcon v-if="!busy" name="check" />{{ expanded ? '通过' : '通过审核' }}
        </el-button>
      </template>
    </div>
  </article>
</template>

<style scoped>
.decision { flex: 1; display: flex; flex-direction: column; min-height: 0; overflow: auto; padding-bottom: 20px; }
.letter {
  display: flex; flex-direction: column; flex: 1; min-height: 155px; overflow: auto; padding: 18px;
  border: 1px solid #e0e9f1; border-radius: 13px; overflow-wrap: anywhere;
  background: linear-gradient(#f9fbfdc9, #f9fbfdc9), url('../assets/stamp.svg') right 18px bottom 12px / 104px auto no-repeat #f9fbfd;
}
.letter > * { flex-shrink: 0; }
.author { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; font-size: 15px; }
.author strong { min-width: 0; }
.profile { display: grid; place-items: center; width: 36px; height: 36px; border-radius: 50%; background: #dceeff; color: var(--el-color-primary); }
.author time { margin-left: auto; display: flex; align-items: center; gap: 7px; font-size: 13px; color: #4c6680; }
.letter > .full-content {
  margin: 12px 0 0; font-size: 16px; line-height: 2.25;
  background: repeating-linear-gradient(transparent 0 calc(2.25em - 1px), #dce7f0 calc(2.25em - 1px) 2.25em);
}
.letter > .full-content:last-child { flex-grow: 1; }
.audit-result { margin-top: 16px; padding: 12px; border-radius: 9px; background: #fff5e5; color: #704410; }
.audit-result p { margin: 5px 0 0; line-height: 1.6; font-size: 14px; }
.flow { display: flex; align-items: center; gap: 12px; padding: clamp(15px, 2.55vh, 25px) 6px; }
.flow > div { display: flex; align-items: center; gap: 9px; font-size: 14px; font-weight: 650; }
.flow > div:not(:last-child) { flex: 1; }
.flow > div:not(:last-child)::after { content: ''; flex: 1; border-top: 1px solid #bcd9f5; }
.flow > div:nth-child(2)::after { border-top-style: dashed; }
.flow small { display: block; font-weight: 400; font-size: 12px; }
.flow .wall-icon { width: 30px; height: 30px; padding: 6px; border-radius: 50%; background: #0d7bcd; color: white; }
.flow > div:nth-child(2) .wall-icon { background: #e4f2ff; color: #0668b8; }
.flow > div:nth-child(3) :is(.wall-icon, small) { color: #985307; }
.flow > div:nth-child(3) .wall-icon { background: #fff1db; }
.reason { border-top: 1px solid var(--hairline); padding: 15px 0; }
.reason label { display: block; margin-bottom: 10px; font-size: 15px; font-weight: 650; }
.reason small { margin-left: 7px; font-size: 13px; font-weight: 400; }
.reason :deep(textarea) { padding: 8px 14px 15px; }
.dialog-actions { margin: 0; gap: 12px; }
.dialog-actions .el-button { width: 120px; height: 44px; font-size: 15px; }
.dialog-actions .el-button--primary { width: 136px; }
.dialog-actions .wall-icon { margin-right: 6px; }
.expanded { min-height: 100%; overflow: visible; padding: 0; }
.expanded .letter { overflow: visible; flex: 1 0 auto; }
@media (max-width: 550px) {
  .flow { gap: 4px; justify-content: space-between; padding: 12px 0; }
  .flow > div { flex-direction: column; text-align: center; font-size: 13px; }
  .flow > div:not(:last-child) { flex: none; }
  .flow > div:not(:last-child)::after { display: none; }
  .dialog-actions .el-button { width: auto; flex: 1; padding-inline: 6px; min-width: 70px; }
}
</style>
