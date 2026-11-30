<script setup lang="ts">
import { shallowRef } from 'vue'
import { request, message, date, type UserItem } from '../api'
import { usePagedList } from '../usePagedList'
import LoadMore from '../components/LoadMore.vue'
const keyword = shallowRef('')
const applied = shallowRef('')
const busy = shallowRef('')
const notice = shallowRef('')
const actionError = shallowRef('')
const { items, loading, hasMore, error, refresh, more } = usePagedList<UserItem>('/users', () => ({ keyword: applied.value }))
function search() { applied.value = keyword.value.trim(); void refresh() }
async function toggle(item: UserItem) {
  if (busy.value || !window.confirm(item.banned ? '确认解封此用户？' : '确认封禁此用户？已有登录会话会立即失效。')) return
  busy.value = item.userCode; actionError.value = ''; notice.value = ''
  try { await request('/users/' + encodeURIComponent(item.userCode) + '/ban', 'PUT', { banned: !item.banned }); notice.value = item.banned ? '用户已解封' : '用户已封禁'; await refresh() }
  catch (failure) { actionError.value = message(failure) }
  finally { busy.value = '' }
}
</script>

<template>
  <section>
    <form class="filters" @submit.prevent="search"><label for="user-keyword">查找用户</label><input id="user-keyword" v-model="keyword" name="keyword" placeholder="昵称或用户 ID" maxlength="100" /><button class="primary" type="submit">查询</button></form>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p><p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
    <div class="panel"><div class="table-scroll"><table><thead><tr><th>用户</th><th>用户 ID</th><th>注册时间</th><th>状态</th><th>操作</th></tr></thead><tbody>
      <tr v-for="item in items" :key="item.id"><td>{{ item.nickname }}</td><td>{{ item.userCode }}</td><td class="time-cell">{{ date(item.createdAt) }}</td><td><span class="badge" :class="{ banned: item.banned }">{{ item.banned ? '已封禁' : '正常' }}</span></td><td><button :class="{ danger: !item.banned }" :disabled="!!busy" @click="toggle(item)">{{ busy === item.userCode ? '处理中…' : item.banned ? '解封' : '封禁' }}</button></td></tr>
    </tbody></table></div><LoadMore :loading="loading" :has-more="hasMore" :error="error" :empty="!items.length" @more="more" @retry="items.length ? more() : refresh()" /></div>
  </section>
</template>
