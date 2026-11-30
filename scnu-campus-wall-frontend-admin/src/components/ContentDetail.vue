<script setup lang="ts">
import { shallowRef, watch } from 'vue'
import { date, type ContentItem } from '../api'
const props = defineProps<{ item: ContentItem | null }>()
const emit = defineEmits<{ close: [] }>()
const dialog = shallowRef<HTMLDialogElement | null>(null)
watch(() => props.item, (item) => { if (item) dialog.value?.showModal(); else dialog.value?.close() }, { flush: 'post' })
</script>

<template>
  <dialog ref="dialog" aria-labelledby="content-detail-title" @close="emit('close')">
    <template v-if="item">
      <h2 id="content-detail-title">内容详情</h2>
      <p class="muted">{{ item.authorId }} · {{ date(item.createdAt) }}</p>
      <p class="full-content">{{ item.content }}</p>
      <div class="images"><a v-for="url in item.images" :key="url" :href="url" target="_blank" rel="noopener noreferrer"><img :src="url" alt="内容图片，点击查看原图" /></a></div>
      <div class="dialog-actions"><button @click="dialog?.close()">关闭</button></div>
    </template>
  </dialog>
</template>
