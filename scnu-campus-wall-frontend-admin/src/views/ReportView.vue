<script setup lang="ts">
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { shallowRef } from 'vue'
import { request, date, message, type ReportItem } from '../api'
import { usePagedList } from '../usePagedList'
import StatusFilter from '../components/StatusFilter.vue'
import RefreshButton from '../components/RefreshButton.vue'
import PaginationBar from '../components/PaginationBar.vue'
import ReportDialog from '../components/ReportDialog.vue'
const emit = defineEmits<{ post: [id: string] }>()
const statuses = { pending: '待处理', accepted: '成立', rejected: '驳回', '': '全部' }
const status = shallowRef('pending')
const selected = shallowRef<ReportItem | null>(null)
const busy = shallowRef(false)
const actionError = shallowRef('')
const { items, loading, page, total, error, refresh, retry, go } = usePagedList<ReportItem>('/reports', (): Record<string, string> => status.value ? { status: status.value } : {})
function open(item: ReportItem) { actionError.value = ''; selected.value = item }
async function process(result: string, reason: string) {
  if (!selected.value || busy.value) return
  if (!reason.trim()) { actionError.value = '请填写处理原因'; return }
  busy.value = true; actionError.value = ''
  try { await request('/reports/' + selected.value.id, 'PUT', { status: result, reason: reason.trim() }); selected.value = null; ElMessage.success({ message: '举报已处理', duration: 3000 }); await retry() }
  catch (failure) { actionError.value = message(failure) }
  finally { busy.value = false }
}
</script>

<template>
  <section>
    <div class="page-heading">
      <h1>举报处理</h1>
      <StatusFilter id="report-filter" v-model="status" label="处理状态" :options="statuses" @change="refresh" />
      <div class="page-actions"><RefreshButton :disabled="loading" @click="retry" /></div>
    </div>

    <div class="panel"><el-table :data="items" row-key="id" empty-text="暂无内容">
      <el-table-column label="举报内容" min-width="320"><template #default="{ row: item }"><strong>{{ item.type }}</strong><p class="excerpt">{{ item.reason }}</p></template></el-table-column>
      <el-table-column prop="reporterId" label="举报用户" min-width="140" show-overflow-tooltip />
      <el-table-column label="提交时间" min-width="180"><template #default="{ row: item }"><span class="time-cell">{{ date(item.createdAt) }}</span></template></el-table-column>
      <el-table-column label="处理状态" width="110"><template #default="{ row: item }"><el-tag :type="item.status === 'pending' ? 'warning' : item.status === 'accepted' ? 'success' : 'info'" effect="light">{{ item.status === 'pending' ? '待处理' : item.status === 'accepted' ? '成立' : '驳回' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="100"><template #default="{ row: item }"><el-button link type="primary" @click="open(item as ReportItem)">{{ item.status === 'pending' ? '处理' : '详情' }}</el-button></template></el-table-column>
    </el-table>
      <PaginationBar :loading="loading" :page="page" :total="total" :error="error" :empty="!items.length"
        :empty-title="status === 'pending' ? '暂无待处理举报' : status ? '当前状态下暂无举报' : '暂无举报'"
        :empty-hint="status === 'pending' ? '新的举报会显示在这里' : ''" @change="go" @retry="retry" />
    </div>
    <ReportDialog :item="selected" :busy="busy" :error="actionError" @close="selected = null" @submit="process" @post="emit('post', $event)" />
  </section>
</template>
