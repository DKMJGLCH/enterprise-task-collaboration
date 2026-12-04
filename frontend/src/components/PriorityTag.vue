<script setup lang="ts">
import { computed } from 'vue'
import type { TaskPriority } from '@/types'
import { TASK_PRIORITY_META } from '@/utils/constants'

const props = defineProps<{
  priority: TaskPriority
  label?: string
}>()

const meta = computed(() => TASK_PRIORITY_META[props.priority] || TASK_PRIORITY_META.MEDIUM)
</script>

<template>
  <span class="priority-tag" :style="{ color: meta.color, background: meta.bg }">
    <span class="priority-tag__mark">
      <i />
      <i />
      <i />
    </span>
    {{ label || meta.label }}
  </span>
</template>

<style scoped>
.priority-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 23px;
  padding: 0 8px;
  border-radius: 7px;
  font-size: 11.5px;
  font-weight: 650;
  line-height: 1;
  white-space: nowrap;
}

.priority-tag__mark {
  display: inline-flex;
  align-items: flex-end;
  gap: 1.5px;
  height: 9px;
}

.priority-tag__mark i {
  display: block;
  width: 2px;
  border-radius: 1px;
  background: currentColor;
}

.priority-tag__mark i:nth-child(1) {
  height: 4px;
}

.priority-tag__mark i:nth-child(2) {
  height: 7px;
}

.priority-tag__mark i:nth-child(3) {
  height: 9px;
}
</style>
