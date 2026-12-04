<script setup lang="ts">
import { ref, watch } from 'vue'
import type { CategoryItem } from '../api'
const props = defineProps<{ item: CategoryItem | null; busy: boolean; error: string }>()
const emit = defineEmits<{ close: []; submit: [value: { code: string; label: string; sortOrder: number; publishable: boolean }] }>()
const code = ref('')
const label = ref('')
const sortOrder = ref(0)
const publishable = ref('true')
watch(() => props.item, item => {
  code.value = item?.code ?? ''; label.value = item?.label ?? ''
  sortOrder.value = item?.sortOrder ?? 0; publishable.value = String(item?.publishable ?? true)
}, { immediate: true })
</script>

<template>
  <el-drawer :model-value="true" :title="item ? '编辑分类' : '新增分类'" size="600px" :close-on-click-modal="!busy" :close-on-press-escape="!busy" :show-close="!busy" @close="emit('close')">
    <form @submit.prevent="emit('submit', { code, label, sortOrder: Number(sortOrder), publishable: publishable === 'true' })">
      <label for="category-code">分类代码</label>
      <el-input id="category-code" v-model="code" name="categoryCode" required maxlength="24" :disabled="!!item || busy" />
      <p class="muted">小写字母开头，可含数字和下划线，创建后不可修改。</p>
      <label for="category-label">分类名称</label>
      <el-input id="category-label" v-model="label" name="categoryLabel" required maxlength="24" :disabled="busy" />
      <label for="category-order">排序</label>
      <el-input id="category-order" v-model="sortOrder" name="sortOrder" type="number" min="0" max="65535" step="1" required :disabled="busy" />
      <p class="muted">数值越小越靠前，相同数值按分类代码排序。</p>
      <label for="category-publishable">允许用户发布</label>
      <select id="category-publishable" v-model="publishable" name="categoryPublishable" :disabled="busy"><option value="true">允许</option><option value="false">不允许</option></select>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <div class="dialog-actions"><el-button :disabled="busy" @click="emit('close')">取消</el-button><el-button type="primary" native-type="submit" :disabled="busy">{{ busy ? '正在保存…' : '保存分类' }}</el-button></div>
    </form>
  </el-drawer>
</template>
