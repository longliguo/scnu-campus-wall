<script setup lang="ts">
import { ElConfigProvider } from 'element-plus/es/components/config-provider/index.mjs'
import zhCn from 'element-plus/es/locale/lang/zh-cn.mjs'
import { ElPagination } from 'element-plus/es/components/pagination/index.mjs'
defineProps<{
  loading: boolean; page: number; total: number; error: string; disabled?: boolean
  empty: boolean; emptyTitle: string; emptyHint?: string
}>()
const emit = defineEmits<{ change: [page: number]; retry: [] }>()
</script>

<template>
  <div class="list-footer" :aria-busy="loading">
    <p v-if="loading" role="status">正在加载…</p>
    <template v-else-if="error"><p role="alert">{{ error }}</p><el-button @click="emit('retry')">重试加载</el-button></template>
    <div v-else-if="empty" class="empty-state">
      <img src="../assets/no-messages.svg" alt="" />
      <h3>{{ emptyTitle }}</h3>
      <p v-if="emptyHint">{{ emptyHint }}</p>
    </div>
    <ElConfigProvider :locale="zhCn">
      <ElPagination :current-page="page" :page-size="20" :total="total" :disabled="disabled || loading || !!error" :pager-count="5"
        :layout="total > 20 ? 'total, prev, pager, next, jumper' : 'total, prev, pager, next'" @current-change="emit('change', $event)" />
    </ElConfigProvider>
  </div>
</template>
