<script setup lang="ts">
import { shallowRef, watch } from 'vue'
import { request, message, type ContentItem } from '../api'
import { usePagedList } from '../usePagedList'
import LoadMore from '../components/LoadMore.vue'
import ContentTable from '../components/ContentTable.vue'
import ContentDetail from '../components/ContentDetail.vue'
const props = defineProps<{ kind: 'posts' | 'comments'; initialKeyword: string }>()
const emit = defineEmits<{ post: [id: string] }>()
const keyword = shallowRef(props.initialKeyword)
const applied = shallowRef(props.initialKeyword)
const selected = shallowRef<ContentItem | null>(null)
const busyId = shallowRef('')
const notice = shallowRef('')
const actionError = shallowRef('')
const { items, loading, hasMore, error, refresh, more } = usePagedList<ContentItem>('/' + props.kind, () => ({ keyword: applied.value }))
function search() { applied.value = keyword.value.trim(); void refresh() }
watch(() => props.initialKeyword, (value) => { keyword.value = value; search() })
async function remove(item: ContentItem) {
  if (busyId.value || !window.confirm('确认删除这条内容？此操作不提供恢复。')) return
  busyId.value = item.id
  notice.value = ''; actionError.value = ''
  try { await request(props.kind === 'posts' ? '/posts/' + item.id : '/posts/' + item.postId + '/comments/' + item.id, 'DELETE'); notice.value = '内容已删除'; await refresh() }
  catch (failure) { actionError.value = message(failure) }
  finally { busyId.value = '' }
}
</script>

<template>
  <section>
    <form class="filters" @submit.prevent="search"><label for="content-keyword">查找内容</label><input id="content-keyword" v-model="keyword" name="keyword" placeholder="正文、内容 ID 或用户 ID" maxlength="100" /><button class="primary" type="submit">查询</button></form>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p><p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
    <div class="panel"><ContentTable :items="items" :busy-id="busyId" :comments="kind === 'comments'" @detail="selected = $event" @remove="remove" @post="emit('post', $event)" />
      <LoadMore :loading="loading" :has-more="hasMore" :error="error" :empty="!items.length" @more="more" @retry="items.length ? more() : refresh()" />
    </div>
    <ContentDetail :item="selected" @close="selected = null" />
  </section>
</template>
