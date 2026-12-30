<script setup lang="ts">
defineProps<{ id: string; label: string; options: Record<string, string>; disabled?: boolean }>()
const value = defineModel<string>({ required: true })
const emit = defineEmits<{ change: [] }>()
function choose(key: string) {
  if (value.value === key) return
  value.value = key
  emit('change')
}
</script>

<template>
  <div class="status-filter" role="group" :aria-label="label">
    <button v-for="(text, key) in options" :key="key" type="button"
      :aria-pressed="value === key" :disabled="disabled" @click="choose(key)">{{ text }}</button>
    <select :id="id" v-model="value" :aria-label="label" :disabled="disabled" @change="emit('change')">
      <option v-for="(text, key) in options" :key="key" :value="key">{{ text }}</option>
    </select>
  </div>
</template>

<style scoped>
.status-filter { display: flex; align-items: center; border-radius: 11px; padding: 4px; background: #e7ecf1; gap: 1px; }
button { padding: 0 12px; min-height: 30px; border-radius: 8px; color: #40566b; font-size: 14px; white-space: nowrap; }
button:hover { background: #f5f8fa; }
button[aria-pressed=true] { background: white; color: #0667b8; font-weight: 650; box-shadow: 0 1px 4px #244c671a; }
select { display: none; }
@media (max-width: 1100px) {
  .status-filter { padding: 0; }
  button { display: none; }
  select { display: block; }
}
</style>
