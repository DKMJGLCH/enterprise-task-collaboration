<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsOption } from 'echarts'

echarts.use([BarChart, LineChart, PieChart, GridComponent, LegendComponent, TooltipComponent, CanvasRenderer])

const props = withDefaults(
  defineProps<{
    option: EChartsOption
    height?: string
    loading?: boolean
  }>(),
  { height: '320px', loading: false },
)

const chartRef = ref<HTMLDivElement | null>(null)
let instance: ReturnType<typeof echarts.init> | null = null
let observer: ResizeObserver | null = null

function render() {
  if (!instance) return
  instance.setOption(props.option, true)
  if (props.loading) instance.showLoading('default', { color: '#6366f1', textColor: '#64748b', maskColor: 'rgba(255,255,255,0.7)' })
  else instance.hideLoading()
}

onMounted(async () => {
  await nextTick()
  if (!chartRef.value) return
  instance = echarts.init(chartRef.value, undefined, { renderer: 'canvas' })
  render()
  observer = new ResizeObserver(() => instance?.resize())
  observer.observe(chartRef.value)
})

watch(
  () => props.option,
  () => render(),
  { deep: true },
)

watch(
  () => props.loading,
  () => render(),
)

onBeforeUnmount(() => {
  observer?.disconnect()
  instance?.dispose()
  instance = null
})
</script>

<template>
  <div ref="chartRef" class="chart-panel" :style="{ height }" />
</template>

<style scoped>
.chart-panel {
  width: 100%;
  min-width: 0;
}
</style>
