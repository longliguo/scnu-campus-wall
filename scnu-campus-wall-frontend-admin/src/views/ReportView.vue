<script setup lang="ts">
import { shallowRef } from 'vue'
import { request, date, message, type ReportItem } from '../api'
import { usePagedList } from '../usePagedList'
import LoadMore from '../components/LoadMore.vue'
import ReportDialog from '../components/ReportDialog.vue'
const emit = defineEmits<{ post: [id: string] }>()
const status = shallowRef('pending')
const selected = shallowRef<ReportItem | null>(null)
const busy = shallowRef(false)
const notice = shallowRef('')
const actionError = shallowRef('')
const { items, loading, hasMore, error, refresh, more } = usePagedList<ReportItem>('/reports', (): Record<string, string> => status.value ? { status: status.value } : {})
function open(item: ReportItem) { actionError.value = ''; selected.value = item }
async function process(result: string, reason: string) {
  if (!selected.value || busy.value) return
  if (!reason.trim()) { actionError.value = '请填写处理原因'; return }
  busy.value = true; actionError.value = ''; notice.value = ''
  try { await request('/reports/' + selected.value.id, 'PUT', { status: result, reason: reason.trim() }); selected.value = null; notice.value = '举报已处理'; await refresh() }
  catch (failure) { actionError.value = message(failure) }
  finally { busy.value = false }
}
</script>

<template>
  <section>
    <div class="filters"><label for="report-filter">处理状态</label><select id="report-filter" v-model="status" @change="refresh"><option value="pending">待处理</option><option value="accepted">成立</option><option value="rejected">驳回</option><option value="">全部</option></select><button @click="refresh">刷新</button></div>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p>
    <div class="panel"><div class="table-scroll"><table><thead><tr><th>举报内容</th><th>举报用户</th><th>时间</th><th>状态</th><th>操作</th></tr></thead><tbody>
      <tr v-for="item in items" :key="item.id"><td class="content-cell"><strong>{{ item.type }}</strong><p class="excerpt">{{ item.reason }}</p></td><td>{{ item.reporterId }}</td><td class="time-cell">{{ date(item.createdAt) }}</td><td><span class="badge">{{ item.status === 'pending' ? '待处理' : item.status === 'accepted' ? '成立' : '驳回' }}</span></td><td><button @click="open(item)">{{ item.status === 'pending' ? '处理' : '详情' }}</button></td></tr>
    </tbody></table></div><LoadMore :loading="loading" :has-more="hasMore" :error="error" :empty="!items.length" @more="more" @retry="items.length ? more() : refresh()" /></div>
    <ReportDialog :item="selected" :busy="busy" :error="actionError" @close="selected = null" @submit="process" @post="emit('post', $event)" />
  </section>
</template>
