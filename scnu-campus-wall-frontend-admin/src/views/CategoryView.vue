<script setup lang="ts">
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { onMounted, shallowRef } from 'vue'
import { request, message, type CategoryItem } from '../api'
import CategoryForm from '../components/CategoryForm.vue'
const items = shallowRef<CategoryItem[]>([])
const loading = shallowRef(false)
const error = shallowRef('')
const editing = shallowRef(false)
const selected = shallowRef<CategoryItem | null>(null)
const busy = shallowRef(false)
const actionError = shallowRef('')
async function refresh() {
  loading.value = true; error.value = ''
  try { items.value = await request<CategoryItem[]>('/categories') }
  catch (failure) { error.value = message(failure) }
  finally { loading.value = false }
}
function open(item: CategoryItem | null) { selected.value = item; actionError.value = ''; editing.value = true }
async function save(value: { code: string; label: string; sortOrder: number; publishable: boolean }) {
  if (busy.value) return
  busy.value = true; actionError.value = ''
  try {
    const body = { label: value.label.trim(), sortOrder: value.sortOrder, publishable: value.publishable }
    await request(selected.value ? '/categories/' + selected.value.id : '/categories', selected.value ? 'PUT' : 'POST',
      selected.value ? body : { ...body, code: value.code.trim() })
    editing.value = false; ElMessage.success({ message: '分类已保存', duration: 3000 }); await refresh()
  } catch (failure) { actionError.value = message(failure) }
  finally { busy.value = false }
}
onMounted(refresh)
</script>

<template>
  <section>
    <div class="filters"><el-button type="primary" @click="open(null)">新增分类</el-button><el-button :disabled="loading" @click="refresh">刷新</el-button></div>
    <p class="muted">分类名称和排序同步用于用户端；不允许用户发布的分类仍可浏览。</p>

    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <div class="panel"><el-table :data="items" row-key="id" :empty-text="loading ? '正在加载…' : '暂无分类'">
      <el-table-column prop="label" label="分类名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="code" label="分类代码" min-width="160" show-overflow-tooltip />
      <el-table-column prop="sortOrder" label="排序" width="100" />
      <el-table-column label="用户发布" width="110"><template #default="{ row }"><el-tag :type="row.publishable ? 'success' : 'info'">{{ row.publishable ? '允许' : '不允许' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="100"><template #default="{ row }"><el-button link type="primary" @click="open(row as CategoryItem)">编辑</el-button></template></el-table-column>
    </el-table></div>
    <CategoryForm v-if="editing" :item="selected" :busy="busy" :error="actionError" @close="editing = false" @submit="save" />
  </section>
</template>
