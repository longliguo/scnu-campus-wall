<script setup lang="ts">
import { ElMessageBox } from 'element-plus/es/components/message-box/index.mjs'
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { shallowRef } from 'vue'
import { request, message, date, type UserItem } from '../api'
import { usePagedList } from '../usePagedList'
import RefreshButton from '../components/RefreshButton.vue'
import PaginationBar from '../components/PaginationBar.vue'
const keyword = shallowRef('')
const applied = shallowRef('')
const busy = shallowRef('')
const actionError = shallowRef('')
const { items, loading, page, total, error, refresh, retry, go } = usePagedList<UserItem>('/users', () => ({ keyword: applied.value }))
function search() { applied.value = keyword.value.trim(); void refresh() }
async function toggle(item: UserItem) {
  if (busy.value) return
  const confirmed = await ElMessageBox.confirm(item.banned ? '确认解封此用户？' : '确认封禁此用户？已有登录会话会立即失效。', '用户状态', { confirmButtonText: '确认', cancelButtonText: '取消', type: 'warning' }).then(() => true, () => false)
  if (!confirmed) return
  busy.value = item.userCode; actionError.value = ''
  try { await request('/users/' + encodeURIComponent(item.userCode) + '/ban', 'PUT', { banned: !item.banned }); ElMessage.success({ message: item.banned ? '用户已解封' : '用户已封禁', duration: 3000 }); await retry() }
  catch (failure) { actionError.value = message(failure) }
  finally { busy.value = '' }
}
</script>

<template>
  <section>
    <div class="page-heading">
      <h1>用户管理</h1>
      <form class="filters" @submit.prevent="search">
        <label class="sr-only" for="user-keyword">查找用户</label>
        <el-input id="user-keyword" v-model="keyword" name="keyword" placeholder="昵称或用户 ID" maxlength="100" clearable @clear="search" />
        <el-button type="primary" native-type="submit">查询</el-button>
      </form>
      <div class="page-actions"><RefreshButton :disabled="loading" @click="retry" /></div>
    </div>
    <p v-if="actionError" class="error" role="alert">{{ actionError }}</p>
    <div class="panel"><el-table :data="items" row-key="id" empty-text="暂无内容">
      <el-table-column prop="nickname" label="用户" min-width="180" show-overflow-tooltip />
      <el-table-column prop="userCode" label="用户 ID" min-width="180" show-overflow-tooltip />
      <el-table-column label="注册时间" min-width="180"><template #default="{ row: item }"><span class="time-cell">{{ date(item.createdAt) }}</span></template></el-table-column>
      <el-table-column label="状态" width="110"><template #default="{ row: item }"><el-tag :type="item.banned ? 'danger' : 'success'">{{ item.banned ? '已封禁' : '正常' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="100"><template #default="{ row: item }"><el-button link :type="item.banned ? 'primary' : 'danger'" :disabled="!!busy" @click="toggle(item as UserItem)">{{ busy === item.userCode ? '处理中…' : item.banned ? '解封' : '封禁' }}</el-button></template></el-table-column>
    </el-table>
      <PaginationBar :loading="loading" :page="page" :total="total" :error="error" :empty="!items.length"
        :empty-title="applied ? '未找到匹配的用户' : '暂无用户'"
        :empty-hint="applied ? '试试其他昵称或用户 ID' : '新注册的用户会显示在这里'" @change="go" @retry="retry" />
    </div>
  </section>
</template>
