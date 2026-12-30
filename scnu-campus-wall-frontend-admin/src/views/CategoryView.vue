<script setup lang="ts">
import { ElMessage } from 'element-plus/es/components/message/index.mjs'
import { computed, onMounted, shallowRef } from 'vue'
import { request, message, type CategoryItem } from '../api'
import CategoryForm from '../components/CategoryForm.vue'
import CategoryPreview from '../components/CategoryPreview.vue'
import RefreshButton from '../components/RefreshButton.vue'
import StatusFilter from '../components/StatusFilter.vue'
import WallIcon from '../components/WallIcon.vue'
const items = shallowRef<CategoryItem[]>([])
const filter = shallowRef('all')
const publishable = computed(() => items.value.filter(item => item.publishable))
const browseOnly = computed(() => items.value.filter(item => !item.publishable))
const filters = computed(() => ({
  all: '全部 ' + items.value.length,
  publish: '允许发布 ' + publishable.value.length,
  browse: '仅浏览 ' + browseOnly.value.length,
}))
const visible = computed(() => filter.value === 'all' ? items.value : filter.value === 'publish' ? publishable.value : browseOnly.value)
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
    editing.value = false; filter.value = 'all'; ElMessage.success({ message: '分类已保存', duration: 3000 }); await refresh()
  } catch (failure) { actionError.value = message(failure) }
  finally { busy.value = false }
}
onMounted(refresh)
</script>

<template>
  <section>
    <div class="page-heading">
      <h1>分类管理</h1>
      <StatusFilter id="category-filter" v-model="filter" label="发布权限" :options="filters" />
      <div class="page-actions">
        <el-button type="primary" @click="open(null)"><WallIcon name="plus" />新增分类</el-button>
        <RefreshButton :disabled="loading" @click="refresh" />
      </div>
    </div>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <div class="panel category-layout">
      <div class="category-list">
        <el-table :data="visible" row-key="id">
          <el-table-column prop="label" label="分类名称" min-width="138" show-overflow-tooltip />
          <el-table-column prop="code" label="分类代码" min-width="130" show-overflow-tooltip />
          <el-table-column prop="sortOrder" label="排序" width="92" sortable />
          <el-table-column label="用户发布" width="120">
            <template #default="{ row }">
              <el-tag :type="row.publishable ? 'success' : 'info'">{{ row.publishable ? '允许发布' : '不允许发布' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="102">
            <template #default="{ row }">
              <el-button link type="primary" @click="open(row as CategoryItem)"><WallIcon name="edit" />编辑</el-button>
            </template>
          </el-table-column>
        </el-table>
        <p v-if="loading" role="status">正在加载…</p>
        <p v-else-if="!visible.length && !error">暂无分类</p>
        <div class="category-total"><span>共 {{ visible.length }} 个分类</span><span>排序数值越小，展示越靠前</span></div>
      </div>
      <CategoryPreview v-if="!loading && !error" :publishable="publishable" :browse-only="browseOnly" />
    </div>
    <CategoryForm v-if="editing" :item="selected" :busy="busy" :error="actionError" @close="editing = false" @submit="save" />
  </section>
</template>

<style scoped>
.category-layout { display: grid; grid-template-columns: minmax(0, 1.5fr) minmax(366px, 1fr); min-height: calc(100dvh - var(--top) - 62px - var(--gutter)); }
.category-list { display: flex; min-width: 0; flex-direction: column; }
.category-list p { text-align: center; padding: 20px; color: #536981; }
.category-list :deep(.el-table td.el-table__cell) { height: clamp(61px, calc((100dvh - var(--top) - 205px) / 7), 96px); }
.category-list :deep(.el-table__body .el-table__cell:first-child) { font-weight: 650; }
.category-total { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 8px; padding: 19px 20px; margin-top: auto; font-size: 14px; color: #536981; }
@media (max-width: 1200px) {
  .category-layout { grid-template-columns: minmax(0, 1fr); min-height: auto; }
}
@media (max-width: 590px) {
  .page-heading :deep(.status-filter) { order: 1; width: 100%; }
}
</style>
