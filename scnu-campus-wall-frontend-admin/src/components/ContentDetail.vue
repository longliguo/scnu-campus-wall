<script setup lang="ts">
import { date, type ContentItem } from '../api'
defineProps<{ item: ContentItem | null }>()
const emit = defineEmits<{ close: [] }>()
</script>

<template>
  <el-drawer v-if="item" :model-value="!!item" title="内容详情" size="600px" @close="emit('close')">
    <template v-if="item">

      <p class="muted">{{ item.authorId }} · {{ date(item.createdAt) }}</p>
      <p class="full-content">{{ item.content }}</p>
      <div class="images"><a v-for="url in item.images" :key="url" :href="url" target="_blank" rel="noopener noreferrer"><img :src="url" alt="内容图片，点击查看原图" /></a></div>
      <div class="dialog-actions"><el-button @click="emit('close')">关闭</el-button></div>
    </template>
  </el-drawer>
</template>
