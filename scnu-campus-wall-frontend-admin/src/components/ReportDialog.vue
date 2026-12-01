<script setup lang="ts">
import { shallowRef, watch } from 'vue'
import { date, type ReportItem } from '../api'
const props = defineProps<{ item: ReportItem | null; busy: boolean; error: string }>()
const emit = defineEmits<{ close: []; submit: [status: string, reason: string]; post: [id: string] }>()
const status = shallowRef('accepted')
const reason = shallowRef('')
watch(() => props.item, (item) => { if (item) { status.value = 'accepted'; reason.value = '' } })
</script>

<template>
  <el-drawer v-if="item" :model-value="!!item" title="举报详情" size="600px" :close-on-click-modal="!busy" :close-on-press-escape="!busy" :show-close="!busy" @close="emit('close')">
    <template v-if="item">

      <p class="muted">举报用户：{{ item.reporterId }} · {{ date(item.createdAt) }}</p>
      <p><strong>{{ item.type }}</strong></p><p class="full-content">{{ item.reason }}</p>
      <div class="images"><a v-for="url in item.images" :key="url" :href="url" target="_blank" rel="noopener noreferrer"><img :src="url" alt="举报证据，点击查看原图" /></a></div>
      <el-button :disabled="busy" @click="emit('close'); emit('post', item.postId)">查看原帖</el-button>
      <form v-if="item.status === 'pending'" @submit.prevent="emit('submit', status, reason)">
        <label for="report-status">处理结果</label><select id="report-status" v-model="status" :disabled="busy"><option value="accepted">成立</option><option value="rejected">驳回</option></select>
        <label for="processing-reason">处理原因</label><el-input type="textarea" id="processing-reason" v-model="reason" name="processingReason" required maxlength="200" :rows="4" :disabled="busy" />
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <div class="dialog-actions"><el-button native-type="button" :disabled="busy" @click="emit('close')">取消</el-button><el-button type="primary" :disabled="busy" native-type="submit">{{ busy ? '正在处理…' : '确认处理' }}</el-button></div>
      </form>
      <template v-else><p>处理结果：{{ item.status === 'accepted' ? '成立' : '驳回' }}</p><p class="full-content">{{ item.processingReason }}</p><p class="muted">处理人：{{ item.processedBy }} · {{ date(item.processedAt) }}</p><div class="dialog-actions"><el-button @click="emit('close')">关闭</el-button></div></template>
    </template>
  </el-drawer>
</template>
