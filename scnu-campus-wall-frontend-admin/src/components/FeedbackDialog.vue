<script setup lang="ts">
import { ref } from 'vue'
import { date, type FeedbackItem } from '../api'
defineProps<{ item: FeedbackItem; busy: boolean; error: string }>()
const emit = defineEmits<{ close: []; submit: [remark: string] }>()
const remark = ref('')
</script>

<template>
  <el-drawer :model-value="true" title="反馈详情" size="600px" :close-on-click-modal="!busy" :close-on-press-escape="!busy" :show-close="!busy" @close="emit('close')">
    <p class="muted">反馈用户：{{ item.userId }} · {{ date(item.createdAt) }}</p>
    <p class="full-content">{{ item.content }}</p>
    <form v-if="item.status === 'pending'" @submit.prevent="emit('submit', remark)">
      <label for="processing-remark">处理备注</label>
      <el-input id="processing-remark" v-model="remark" type="textarea" name="processingRemark" required maxlength="200" :rows="4" :disabled="busy" />
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <div class="dialog-actions"><el-button :disabled="busy" @click="emit('close')">取消</el-button><el-button type="primary" native-type="submit" :disabled="busy">{{ busy ? '正在处理…' : '确认处理' }}</el-button></div>
    </form>
    <template v-else><p>状态：已处理</p><p class="full-content">{{ item.processingRemark }}</p><p class="muted">处理人：{{ item.processedBy }}</p><p class="muted">修改时间：{{ date(item.updatedAt) }}</p><div class="dialog-actions"><el-button @click="emit('close')">关闭</el-button></div></template>
  </el-drawer>
</template>
