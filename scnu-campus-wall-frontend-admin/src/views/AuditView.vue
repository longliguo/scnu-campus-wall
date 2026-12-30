<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, shallowRef, useTemplateRef, watch } from 'vue'
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { request, message, date } from '../api'
import { usePagedList } from '../usePagedList'
import PaginationBar from '../components/PaginationBar.vue'
import AuditDecision from '../components/AuditDecision.vue'
import AuditSettings from '../components/AuditSettings.vue'
import StatusFilter from '../components/StatusFilter.vue'
import RefreshButton from '../components/RefreshButton.vue'
import WallIcon from '../components/WallIcon.vue'

export interface AuditItem {
  id: string; scene: string; authorId: string; text: string; images: string[]
  status: string; reason: string; createdAt: string; source: string | null
}
const labels: Record<string, string> = { POST: '帖子', COMMENT: '评论', PROFILE: '个人资料' }
const queueTime = new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const statusLabels: Record<string, string> = {
  PENDING: '待人工审核', WAITING: '待审核', PROCESSING: '审核中', APPROVED: '已通过', REJECTED: '未通过', ERROR: '审核异常',
}
const status = shallowRef('PENDING')
const { items, loading, page, total, error, retry, go } = usePagedList<AuditItem>('/audits', () => ({ status: status.value }))
const busy = shallowRef(false)
const actionError = shallowRef('')
const reason = shallowRef('')
const index = shallowRef(0)
const selected = computed(() => items.value[index.value])
const queue = useTemplateRef<HTMLElement>('queue')
const settingsOpen = shallowRef(false)
const expanded = shallowRef(false)
const narrowScreen = window.matchMedia('(max-width: 1000px)')
const narrow = shallowRef(narrowScreen.matches)
function resize() { narrow.value = narrowScreen.matches }
onMounted(() => narrowScreen.addEventListener('change', resize))
onUnmounted(() => narrowScreen.removeEventListener('change', resize))

watch(items, () => {
  index.value = 0
  if (queue.value) queue.value.scrollTop = 0
})
watch(() => selected.value?.id, () => { reason.value = ''; actionError.value = '' })
function open(position: number, expand = false) {
  if (busy.value || loading.value || error.value) return
  index.value = position
  expanded.value = expand || narrow.value
  nextTick(() => queue.value?.querySelector('.selected')?.scrollIntoView({ block: 'nearest' }))
}
async function decide(approved: boolean, note: string) {
  if (!selected.value || busy.value || loading.value || error.value || selected.value.status !== 'PENDING') return
  busy.value = true; actionError.value = ''
  try {
    await request('/audits/' + selected.value.id + '/decision', 'POST', { approved, reason: note })
    expanded.value = false
    reason.value = ''
    ElMessage.success(approved ? '审核已通过' : '审核已拒绝')
    await retry()
  } catch (failure) { actionError.value = message(failure) }
  finally { busy.value = false }
}
</script>

<template>
  <section class="audit-page">
    <div class="page-heading">
      <h1>内容审核</h1>
      <StatusFilter id="audit-filter" v-model="status" label="审核状态" :options="statusLabels"
        :disabled="busy" @change="go(1)" />
      <div class="page-actions">
        <el-button :disabled="busy" @click="settingsOpen = true"><WallIcon name="settings" />自动审核配置</el-button>
        <RefreshButton :disabled="busy || loading" @click="retry" />
      </div>
    </div>
    <div class="panel audit-layout" :class="{ empty: !items.length }">
      <section class="audit-list">
        <div class="audit-heading">
          <h2><WallIcon name="queue" />审核队列</h2>
          <span class="muted">{{ statusLabels[status] }}</span>
        </div>
        <div v-if="items.length" ref="queue" class="queue">
          <el-table :data="items" row-key="id" :show-header="false" aria-label="审核队列">
            <el-table-column>
              <template #default="{ row, $index }">
                <div class="queue-row" :class="{ selected: index === $index }">
                  <button class="queue-open" :data-scene="row.scene" title="展开查看审核详情"
                    :disabled="busy || loading || !!error" @click="open($index, true)">
                    <WallIcon :name="row.scene === 'POST' ? 'posts' : row.scene === 'COMMENT' ? 'comments' : 'user'" />
                    <span class="sr-only">查看审核</span>
                  </button>
                  <button class="queue-entry" :aria-pressed="index === $index" :disabled="busy || loading || !!error" @click="open($index)">
                    <strong>{{ row.text?.trim().split('\n', 1)[0] || (row.images.length ? '图片内容' : labels[row.scene]) }}</strong>
                    <span class="queue-meta">
                      <b :data-scene="row.scene">{{ labels[row.scene] || row.scene }}</b>
                      <span>{{ row.authorId }}</span><span class="sr-only">{{ statusLabels[row.status] }}</span>
                    </span>
                    <time :title="date(row.createdAt)">{{ queueTime.format(new Date(row.createdAt)) }}</time>
                  </button>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <PaginationBar :loading="loading" :page="page" :total="total" :error="error" :empty="!items.length"
          :empty-title="'暂无' + statusLabels[status] + '的内容'" :disabled="busy" @change="go" @retry="retry" />
      </section>
      <section v-if="!narrow && items.length" class="audit-detail">
        <div class="audit-heading">
          <h2><WallIcon name="detail" />审核详情</h2>
          <template v-if="selected && !error && !loading">
            <el-tag :type="selected.status === 'APPROVED' ? 'success' : ['REJECTED', 'ERROR'].includes(selected.status) ? 'danger' : 'warning'">
              <WallIcon name="clock" /> {{ statusLabels[selected.status] }}
            </el-tag>
            <div class="record-controls">
              <button class="icon-button" aria-label="上一条" :disabled="busy || !index" @click="open(index - 1)"><WallIcon name="left" /></button>
              <span>{{ index + 1 }} / {{ items.length }}</span>
              <button class="icon-button" aria-label="下一条" :disabled="busy || index === items.length - 1" @click="open(index + 1)"><WallIcon name="right" /></button>
            </div>
          </template>
        </div>
        <p v-if="loading || error" class="muted">{{ loading ? '正在加载…' : '请重试加载审核队列' }}</p>
        <AuditDecision v-else-if="!expanded" :key="selected.id" v-model="reason" :item="selected" :scene="labels[selected.scene]"
          :busy="busy" :error="actionError" @decide="decide" />
      </section>
    </div>
    <el-drawer v-if="expanded && selected" :model-value="true" title="审核内容" size="640px"
      :close-on-click-modal="!busy" :close-on-press-escape="!busy" :show-close="!busy" @close="expanded = false">
      <AuditDecision v-model="reason" :item="selected" :scene="labels[selected.scene]" :busy="busy"
        :error="actionError" expanded @close="expanded = false" @decide="decide" />
    </el-drawer>
    <AuditSettings v-if="settingsOpen" @close="settingsOpen = false" />
  </section>
</template>

<style scoped>
.audit-page { height: 100%; min-height: 560px; display: flex; flex-direction: column; }
.audit-layout { display: grid; flex: 1; grid-template-columns: minmax(320px, 39%) minmax(0, 1fr); grid-template-rows: minmax(0, 1fr); }
.audit-list, .audit-detail { display: flex; flex-direction: column; min-width: 0; }
.audit-list { border-right: 1px solid var(--hairline); }
.audit-layout.empty { grid-template-columns: 1fr; }
.empty .audit-list { border: 0; }
.empty :deep(.list-footer) { flex: 1; display: grid; align-content: center; gap: 10px; justify-items: center; border: 0; }
.audit-heading { min-height: 66px; flex: none; padding: 0 20px; display: flex; align-items: center; gap: 12px; }
.audit-heading .muted, .record-controls { margin-left: auto; font-size: 14px; }
.audit-heading .el-tag { line-height: 24px; }
.record-controls { display: flex; align-items: center; gap: 11px; color: #3c5873; }
.record-controls button { border: 1px solid var(--el-border-color); width: 32px; height: 32px; }
.queue { overflow-y: auto; flex: 1; padding: 0 11px; }
.queue :deep(.el-table) { --el-table-row-hover-bg-color: transparent; }
.queue :deep(.el-table td.el-table__cell), .queue :deep(.el-table .cell) { border: none; padding: 0; }
.queue-row { display: flex; align-items: center; gap: 11px; height: clamp(61px, calc((100dvh - var(--top) - 213px) / 8), 74px); border: 1px solid transparent; border-radius: 12px; padding: 0 11px; }
.queue-row:hover { background: #f4f8fb; }
.queue-row.selected { background: #eaf5ff; border-color: #92caff; }
.queue-open { flex: none; width: 36px; height: 36px; border-radius: 10px; font-size: 16px; }
[data-scene] { color: #0769be; --icon-fill: #c0e3ff; --pale: #e4f2ff; }
[data-scene=COMMENT] { color: #00766b; --icon-fill: #8ad7cb; --pale: #ddf6f1; }
[data-scene=PROFILE] { color: #6050c2; --icon-fill: #bdb8fe; --pale: #ecebff; }
.queue-open { background: var(--pale); }
.queue-open:hover, .selected .queue-open { background: var(--el-color-primary); color: white; --icon-paper: #167fd3; --icon-fill: #65b9fc; }
.queue-entry { position: relative; min-width: 0; flex: 1; text-align: left; height: 100%; display: grid; gap: 2px 9px; align-content: center; grid-template-columns: 1fr auto; }
.queue-entry strong, .queue-meta span:first-of-type { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.queue-entry strong { font-weight: 500; font-size: 15px; color: #233c56; }
.selected strong { font-weight: 650; }
.queue-entry time { grid-area: 1 / 2; font-size: 13px; color: #516981; }
.queue-meta { display: flex; align-items: center; min-width: 0; color: #536981; font-size: 13px; }
.queue-meta b { white-space: nowrap; font-weight: 500; }
.queue-meta b::after { content: ''; display: inline-block; height: 11px; margin-inline: 10px; border-right: 1px solid #c9d7e3; }
.queue-row:not(.selected) .queue-entry::after { content: ''; position: absolute; bottom: -1px; width: 100%; border-bottom: 1px solid var(--hairline); }
.audit-detail { padding: 0 clamp(16px, 1.55vw, 28px); }
.audit-detail .audit-heading { padding: 0; }
.audit-detail > p { text-align: center; margin: auto; }
.audit-list :deep(.list-footer) { padding: 9px 12px; }
.audit-list :deep(.el-pagination) { gap: 4px; font-size: 13px; }
.audit-list :deep(.el-pagination__total) { margin-right: auto; }
.audit-list :deep(.el-pagination__jump) { margin: 0; }
.audit-list :deep(.empty-state) { min-height: 250px; padding-block: 12px; }
@media (max-width: 1150px) {
  .audit-heading { gap: 6px; min-height: 56px; }
  .record-controls { gap: 5px; }
}
@media (max-width: 1000px) {
  .audit-page { height: auto; min-height: 0; }
  .audit-layout { display: block; }
  .audit-list { border: 0; }
  .queue { overflow: visible; }
}
@media (max-width: 520px) {
  .audit-page .page-actions { margin-left: 0; width: 100%; justify-content: space-between; }
  .queue { padding-inline: 5px; }
  .queue-row { padding-inline: 6px; gap: 8px; }
}
</style>
