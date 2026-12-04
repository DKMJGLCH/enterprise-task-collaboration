<script setup lang="ts">
import { computed } from 'vue'
import { avatarGradient, initials } from '@/utils/format'

const props = withDefaults(
  defineProps<{
    name?: string | null
    avatar?: string | null
    seed?: string | number | null
    size?: number
  }>(),
  { size: 34, avatar: null, name: '', seed: null },
)

const background = computed(() => avatarGradient(props.seed ?? props.name))
const label = computed(() => initials(props.name))
const fontSize = computed(() => Math.max(10, Math.round(props.size * 0.34)))
</script>

<template>
  <span
    class="user-avatar"
    :style="{
      width: `${size}px`,
      height: `${size}px`,
      background: avatar ? 'transparent' : background,
      fontSize: `${fontSize}px`,
    }"
    :title="name || ''"
  >
    <img v-if="avatar" :src="avatar" :alt="name || 'avatar'" />
    <span v-else>{{ label }}</span>
  </span>
</template>

<style scoped>
.user-avatar {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 50%;
  color: #fff;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1;
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.24);
  user-select: none;
}

.user-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
</style>
