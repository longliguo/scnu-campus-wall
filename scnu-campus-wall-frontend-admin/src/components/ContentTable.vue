<script setup lang="ts">
import { date, type ContentItem } from '../api'
defineProps<{ items: ContentItem[]; busyId: string; comments: boolean }>()
const emit = defineEmits<{ detail: [item: ContentItem]; remove: [item: ContentItem]; post: [id: string] }>()
</script>

<template>
  <el-table :data="items" row-key="id" empty-text="暂无内容" class="content-table">
    <el-table-column label="内容" min-width="320"><template #default="{ row: item }"><p class="excerpt">{{ item.content || '图片评论' }}</p><small v-if="item.images.length">{{ item.images.length }} 张图片</small><small class="record-id">{{ item.id }}</small></template></el-table-column>
    <el-table-column prop="authorId" label="作者" min-width="140" show-overflow-tooltip />
    <el-table-column label="发布时间" min-width="180"><template #default="{ row: item }"><span class="time-cell">{{ date(item.createdAt) }}</span></template></el-table-column>
    <el-table-column label="操作" :width="comments ? 240 : 160"><template #default="{ row: item }"><el-button link type="primary" @click="emit('detail', item)">详情</el-button><el-button v-if="comments" link @click="emit('post', item.postId)">查看原帖</el-button><el-button link type="danger" data-action="remove" :data-id="item.id" :disabled="!!busyId" @click="emit('remove', item)">{{ busyId === item.id ? '正在删除…' : '删除' }}</el-button></template></el-table-column>
  </el-table>
</template>
