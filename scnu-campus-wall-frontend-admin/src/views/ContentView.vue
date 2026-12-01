<script setup lang="ts">
import { ElMessageBox } from 'element-plus/es/components/message-box/index.mjs'
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { shallowRef, watch } from 'vue'
import { request, message, type ContentItem } from '../api'
import { usePagedList } from '../usePagedList'
import PaginationBar from '../components/PaginationBar.vue'
import ContentTable from '../components/ContentTable.vue'
import ContentDetail from '../components/ContentDetail.vue'
const props = defineProps<{ kind: 'posts' | 'comments'; initialKeyword: string }>()
const emit = defineEmits<{ post: [id: string] }>()
const keyword = shallowRef(props.initialKeyword)
const applied = shallowRef(props.initialKeyword)
const selected = shallowRef<ContentItem | null>(null)
const busyId = shallowRef('')
const actionError = shallowRef('')
const { items, loading, page, total, error, refresh, retry, go } = usePagedList<ContentItem>('/' + props.kind, () => ({ keyword: applied.value }))
function search() { applied.value = keyword.value.trim(); void refresh() }
watch(() => props.initialKeyword, (value) => { keyword.value = value; search() })
async function remove(item: ContentItem) {
  if (busyId.value) return
  const confirmed = await ElMessageBox.confirm('确认删除这条内容？此操作不提供恢复。', '删除内容', { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' }).then(() => true, () => false)
  if (!confirmed) return
  busyId.value = item.id
  actionError.value = ''
  try { await request(props.kind === 'posts' ? '/posts/' + item.id : '/posts/' + item.postId + '/comments/' + item.id, 'DELETE'); ElMessage.success({ message: '内容已删除', duration: 3000 }); await retry() }
  catch (failure) { actionError.value = message(failure) }
  finally { busyId.value = '' }
}
</script>

<template>
  <section>
    <form class="filters" @submit.prevent="search"><label for="content-keyword">查找内容</label><el-input id="content-keyword" v-model="keyword" name="keyword" placeholder="正文、内容 ID 或用户 ID" maxlength="100"  /><el-button type="primary" native-type="submit">查询</el-button></form>
    <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
    <div class="panel"><ContentTable :items="items" :busy-id="busyId" :comments="kind === 'comments'" @detail="selected = $event" @remove="remove" @post="emit('post', $event)" />
      <PaginationBar :loading="loading" :page="page" :total="total" :error="error" :empty="!items.length" @change="go" @retry="retry" />
    </div>
    <ContentDetail :item="selected" @close="selected = null" />
  </section>
</template>
