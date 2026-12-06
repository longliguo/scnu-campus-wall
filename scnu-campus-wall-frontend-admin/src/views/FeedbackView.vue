<script setup lang="ts">
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { shallowRef } from 'vue'
import { request, date, message, type FeedbackItem } from '../api'
import { usePagedList } from '../usePagedList'
import PaginationBar from '../components/PaginationBar.vue'
import FeedbackDialog from '../components/FeedbackDialog.vue'
const status = shallowRef('pending')
const selected = shallowRef<FeedbackItem | null>(null)
const busy = shallowRef(false)
const actionError = shallowRef('')
const { items, loading, page, total, error, refresh, retry, go } = usePagedList<FeedbackItem>('/feedback',
  (): Record<string, string> => status.value ? { status: status.value } : {})
function open(item: FeedbackItem) { selected.value = item; actionError.value = '' }
async function process(remark: string) {
  if (!selected.value || busy.value) return
  if (!remark.trim()) { actionError.value = '请填写处理备注'; return }
  busy.value = true; actionError.value = ''
  try {
    await request('/feedback/' + selected.value.id, 'PUT', { remark: remark.trim() })
    selected.value = null; ElMessage.success({ message: '反馈已处理', duration: 3000 }); await retry()
  } catch (failure) { actionError.value = message(failure) }
  finally { busy.value = false }
}
</script>

<template>
  <section>
    <div class="filters"><label for="feedback-filter">处理状态</label><select id="feedback-filter" v-model="status" @change="refresh"><option value="pending">待处理</option><option value="processed">已处理</option><option value="">全部</option></select><el-button @click="refresh">刷新</el-button></div>

    <div class="panel"><el-table :data="items" row-key="id" empty-text="暂无内容">
      <el-table-column label="反馈内容" min-width="320"><template #default="{ row }"><p class="excerpt">{{ row.content }}</p></template></el-table-column>
      <el-table-column prop="userId" label="反馈用户" min-width="140" show-overflow-tooltip />
      <el-table-column label="提交时间" min-width="180"><template #default="{ row }">{{ date(row.createdAt) }}</template></el-table-column>
      <el-table-column label="状态" width="110"><template #default="{ row }"><el-tag :type="row.status === 'pending' ? 'warning' : 'success'">{{ row.status === 'pending' ? '待处理' : '已处理' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="100"><template #default="{ row }"><el-button link type="primary" @click="open(row as FeedbackItem)">{{ row.status === 'pending' ? '处理' : '详情' }}</el-button></template></el-table-column>
    </el-table><PaginationBar :loading="loading" :page="page" :total="total" :error="error" :empty="!items.length" @change="go" @retry="retry" /></div>
    <FeedbackDialog v-if="selected" :key="selected.id" :item="selected" :busy="busy" :error="actionError" @close="selected = null" @submit="process" />
  </section>
</template>
