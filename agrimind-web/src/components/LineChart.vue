<template>
  <div ref="chartRef" class="line-chart"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  data: { type: Array, default: () => [] }, // [{ label, value }]
  unit: { type: String, default: '' },
  color: { type: String, default: '#6B7A4F' }
})

const chartRef = ref(null)
let chart = null

const render = () => {
  if (!chart) return
  const color = props.color
  chart.setOption({
    grid: { left: '3%', right: '4%', bottom: '8%', top: '14%', containLabel: true },
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(58, 46, 31, 0.92)',
      borderColor: 'transparent',
      textStyle: { color: '#F5EFE0', fontSize: 13 },
      formatter: (params) => {
        const p = params[0]
        return `${p.name}<br/>产量: <b>${Number(p.value).toLocaleString('zh-CN')} ${props.unit}</b>`
      }
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: props.data.map(d => d.label),
      axisLine: { lineStyle: { color: '#D8D1BC' } },
      axisLabel: { color: '#6B5E4A', fontSize: 12 },
      axisTick: { show: false }
    },
    yAxis: {
      type: 'value',
      axisLine: { show: false },
      axisTick: { show: false },
      splitLine: { lineStyle: { color: 'rgba(216, 209, 188, 0.5)', type: 'dashed' } },
      axisLabel: { color: '#A89B7E', fontSize: 12 }
    },
    series: [{
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      data: props.data.map(d => d.value),
      lineStyle: { width: 3, color },
      itemStyle: { color, borderColor: '#FFFCF5', borderWidth: 2 },
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: color + '55' },
          { offset: 1, color: color + '00' }
        ])
      },
      emphasis: { focus: 'series' }
    }]
  })
}

const resize = () => chart?.resize()

onMounted(() => {
  chart = echarts.init(chartRef.value)
  render()
  window.addEventListener('resize', resize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  chart?.dispose()
})
watch(() => props.data, render, { deep: true })
</script>

<style scoped>
.line-chart { width: 100%; height: 280px; }
</style>
