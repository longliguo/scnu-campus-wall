<script setup lang="ts">
import { shallowRef } from 'vue'
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { request, message, date } from '../api'
import { usePagedList } from '../usePagedList'
import PaginationBar from '../components/PaginationBar.vue'
import AuditDecision from '../components/AuditDecision.vue'
import AuditSettings from '../components/AuditSettings.vue'
export interface AuditItem { id: string; scene: string; authorId: string; text: string; images: string[]; status: string; reason: string; createdAt: string }
const selected = shallowRef<AuditItem | null>(null)
const busy = shallowRef(false)
const actionError = shallowRef('')
const status = shallowRef('PENDING')
const statusLabels: Record<string, string> = { WAITING: '待审核', PROCESSING: '审核中', PENDING: '待人工审核', APPROVED: '已通过', REJECTED: '未通过', ERROR: '审核异常' }
const { items, loading, page, total, error, retry, go } = usePagedList<AuditItem>('/audits', () => ({ status: status.value }))
const labels: Record<string, string> = { POST: '帖子', COMMENT: '评论', PROFILE: '个人资料' }
async function decide(approved: boolean, reason: string) {
  if (!selected.value || busy.value) return
  busy.value = true; actionError.value = ''
  try {
    await request('/audits/' + selected.value.id + '/decision', 'POST', { approved, reason })
    selected.value = null
    ElMessage.success(approved ? '审核已通过' : '审核已拒绝')
    await retry()
  } catch (failure) { actionError.value = message(failure) }
  finally { busy.value = false }
}
function open(item: AuditItem) { selected.value = item; actionError.value = '' }
</script>
<template>
  <section class="audit-page">
    <AuditSettings />
    <section class="panel audit-list">
    <div class="audit-toolbar"><h2>审核记录</h2><div class="audit-filter"><label for="audit-filter">审核状态</label>
      <select id="audit-filter" v-model="status" @change="selected = null; go(1)">
        <option v-for="(label, value) in statusLabels" :key="value" :value="value">{{ label }}</option>
      </select>
    </div></div>
    <el-table :data="items" row-key="id" aria-label="待审核内容">
      <el-table-column label="类型" width="110"><template #default="{ row }">{{ labels[row.scene] || row.scene }}</template></el-table-column>
      <el-table-column prop="authorId" label="提交用户" width="160" />
      <el-table-column prop="text" label="内容" show-overflow-tooltip />
      <el-table-column label="提交时间" width="180"><template #default="{ row }">{{ date(row.createdAt) }}</template></el-table-column>
      <el-table-column label="审核状态" width="130"><template #default="{ row }"><el-tag :type="row.status === 'APPROVED' ? 'success' : ['REJECTED', 'ERROR'].includes(row.status) ? 'danger' : 'warning'">{{ statusLabels[row.status] }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="110"><template #default="{ row }"><el-button type="primary" link @click="open(row)">查看审核</el-button></template></el-table-column>
    </el-table>
    <PaginationBar :loading="loading" :page="page" :total="total" :error="error" :empty="!items.length" @change="go" @retry="retry" />
    </section>
    <AuditDecision v-if="selected" :key="selected.id" :item="selected" :busy="busy" :error="actionError" @close="selected = null" @decide="decide" />
  </section>
</template>

<style scoped>
.audit-page { display: grid; gap: 24px; }
.audit-toolbar { padding: 20px 24px; display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
h2 { margin: 0; font-size: 16px; font-weight: 650; }
.audit-filter { display: flex; align-items: center; gap: 12px; font-size: 13px; }
</style>
