<script setup lang="ts">
import { computed } from 'vue'
import type { TaskStatus } from '@/types'
import { TASK_STATUS_META } from '@/utils/constants'

const props = defineProps<{
  status: TaskStatus
  label?: string
  size?: 'small' | 'default'
}>()

const meta = computed(() => TASK_STATUS_META[props.status] || TASK_STATUS_META.TODO)
</script>

<template>
  <span
    class="status-tag"
    :class="{ 'status-tag--small': size === 'small' }"
    :style="{ color: meta.color, background: meta.bg, borderColor: meta.border }"
  >
    <span class="status-tag__dot" :style="{ background: meta.color }" />
    {{ label || meta.label }}
  </span>
</template>

<style scoped>
.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 25px;
  padding: 0 9px;
  border: 1px solid transparent;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 650;
  line-height: 1;
  white-space: nowrap;
}

.status-tag--small {
  height: 22px;
  padding: 0 8px;
  font-size: 11px;
}

.status-tag__dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  box-shadow: 0 0 0 3px rgba(255, 255, 255, 0.42);
}
</style>
