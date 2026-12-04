<script setup lang="ts">
withDefaults(
  defineProps<{
    size?: number
    glow?: boolean
  }>(),
  { size: 40, glow: true },
)
</script>

<template>
  <span
    class="brand-mark"
    :class="{ 'brand-mark--glow': glow }"
    :style="{ width: `${size}px`, height: `${size}px`, borderRadius: `${size * 0.3}px` }"
    aria-hidden="true"
  >
    <svg viewBox="0 0 40 40" fill="none" xmlns="http://www.w3.org/2000/svg">
      <path
        d="M11.5 20.6L17.2 26L28.8 14.2"
        stroke="white"
        stroke-width="3.4"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <path
        d="M8 14.5C8 11.46 10.46 9 13.5 9H26.5C29.54 9 32 11.46 32 14.5V25.5C32 28.54 29.54 31 26.5 31H13.5C10.46 31 8 28.54 8 25.5V14.5Z"
        stroke="rgba(255,255,255,0.34)"
        stroke-width="1.4"
      />
    </svg>
  </span>
</template>

<style scoped>
.brand-mark {
  position: relative;
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background: linear-gradient(140deg, #6366f1 0%, #4f46e5 55%, #06b6d4 100%);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.18), 0 8px 20px -8px rgba(79, 70, 229, 0.7);
}

.brand-mark::after {
  position: absolute;
  top: -30%;
  left: -20%;
  width: 70%;
  height: 70%;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.24);
  filter: blur(14px);
  content: "";
}

.brand-mark svg {
  position: relative;
  z-index: 1;
  width: 100%;
  height: 100%;
}

.brand-mark--glow {
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.18), 0 10px 28px -10px rgba(79, 70, 229, 0.9);
}
</style>
