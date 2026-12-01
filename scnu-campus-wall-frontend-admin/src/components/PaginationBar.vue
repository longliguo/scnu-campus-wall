<script setup lang="ts">
import { ElConfigProvider } from 'element-plus/es/components/config-provider/index.mjs'
import zhCn from 'element-plus/es/locale/lang/zh-cn.mjs'
import { ElPagination } from 'element-plus/es/components/pagination/index.mjs'
defineProps<{ loading: boolean; page: number; total: number; error: string; empty: boolean }>()
const emit = defineEmits<{ change: [page: number]; retry: [] }>()
</script>

<template>
  <div class="list-footer" :aria-busy="loading">
    <p v-if="loading" role="status">正在加载…</p>
    <template v-else-if="error"><p role="alert">{{ error }}</p><el-button @click="emit('retry')">重试加载</el-button></template>
    <p v-else-if="empty">暂无内容</p>
    <ElConfigProvider :locale="zhCn"><ElPagination :current-page="page" :page-size="20" :total="total" :disabled="loading || !!error" :pager-count="5" layout="total, prev, pager, next, jumper" @current-change="emit('change', $event)" /></ElConfigProvider>
  </div>
</template>
