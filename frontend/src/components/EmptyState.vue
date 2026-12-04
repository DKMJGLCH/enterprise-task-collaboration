<script setup lang="ts">
withDefaults(
  defineProps<{
    title?: string
    description?: string
    compact?: boolean
  }>(),
  {
    title: '暂无数据',
    description: '调整筛选条件，或创建第一条内容。',
    compact: false,
  },
)
</script>

<template>
  <div class="empty-state" :class="{ 'empty-state--compact': compact }">
    <div class="empty-state__art" aria-hidden="true">
      <span class="empty-state__sheet empty-state__sheet--back" />
      <span class="empty-state__sheet empty-state__sheet--front">
        <i class="empty-state__line empty-state__line--long" />
        <i class="empty-state__line" />
        <i class="empty-state__line empty-state__line--short" />
      </span>
      <span class="empty-state__orb" />
    </div>
    <h3>{{ title }}</h3>
    <p>{{ description }}</p>
    <div v-if="$slots.default" class="empty-state__actions">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.empty-state {
  display: flex;
  align-items: center;
  flex-direction: column;
  justify-content: center;
  padding: 54px 24px;
  text-align: center;
}

.empty-state--compact {
  padding: 28px 16px;
}

.empty-state__art {
  position: relative;
  width: 92px;
  height: 76px;
  margin-bottom: 18px;
}

.empty-state__sheet {
  position: absolute;
  display: block;
  width: 48px;
  height: 58px;
  border: 1px solid #e4eaff;
  border-radius: 9px;
  background: #fff;
  box-shadow: 0 12px 24px -16px rgba(79, 70, 229, 0.4);
}

.empty-state__sheet--back {
  top: 2px;
  left: 18px;
  transform: rotate(-10deg);
  background: #f3f5ff;
}

.empty-state__sheet--front {
  top: 10px;
  left: 30px;
  padding: 14px 9px;
  transform: rotate(6deg);
}

.empty-state__line {
  display: block;
  width: 22px;
  height: 3px;
  margin-bottom: 6px;
  border-radius: 4px;
  background: #e4e8f3;
}

.empty-state__line--long {
  width: 29px;
  background: #c7d2fe;
}

.empty-state__line--short {
  width: 16px;
}

.empty-state__orb {
  position: absolute;
  right: 7px;
  bottom: 1px;
  width: 25px;
  height: 25px;
  border: 4px solid #fff;
  border-radius: 50%;
  background: linear-gradient(135deg, #6366f1, #22d3ee);
  box-shadow: 0 5px 12px -4px rgba(79, 70, 229, 0.45);
}

h3 {
  color: var(--tf-ink);
  font-size: 14px;
  font-weight: 700;
}

p {
  max-width: 340px;
  margin-top: 5px;
  color: var(--tf-muted);
  font-size: 12.5px;
  line-height: 1.65;
}

.empty-state__actions {
  margin-top: 16px;
}
</style>
