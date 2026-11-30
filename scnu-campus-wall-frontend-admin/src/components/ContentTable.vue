<script setup lang="ts">
import { date, type ContentItem } from '../api'
defineProps<{ items: ContentItem[]; busyId: string; comments: boolean }>()
const emit = defineEmits<{ detail: [item: ContentItem]; remove: [item: ContentItem]; post: [id: string] }>()
</script>

<template>
  <div class="table-scroll">
    <table>
      <thead><tr><th>内容</th><th>作者</th><th>发布时间</th><th>操作</th></tr></thead>
      <tbody>
        <tr v-for="item in items" :key="item.id" :data-id="item.id">
          <td class="content-cell"><p class="excerpt">{{ item.content || '图片评论' }}</p><small v-if="item.images.length">{{ item.images.length }} 张图片</small></td>
          <td>{{ item.authorId }}</td><td class="time-cell">{{ date(item.createdAt) }}</td>
          <td class="actions"><button @click="emit('detail', item)">详情</button><button v-if="comments" @click="emit('post', item.postId)">查看原帖</button><button class="danger" data-action="remove" :disabled="!!busyId" @click="emit('remove', item)">{{ busyId === item.id ? '正在删除…' : '删除' }}</button></td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
