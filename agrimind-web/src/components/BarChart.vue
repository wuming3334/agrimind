<template>
  <div ref="chartRef" class="bar-chart"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  data: { type: Array, default: () => [] }, // [{ label, value }]
  title: { type: String, default: '' },
  unit: { type: String, default: '' },
  color: { type: String, default: '#6B7A4F' }
})

const chartRef = ref(null)
let chart = null

const render = () => {
  if (!chart) return
  chart.setOption({
    grid: { left: '3%', right: '4%', bottom: '8%', top: '12%', containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: 'rgba(58, 46, 31, 0.92)',
      borderColor: 'transparent',
      textStyle: { color: '#F5EFE0', fontSize: 13 },
      formatter: (params) => {
        const p = params[0]
        return `${p.name}<br/>${p.seriesName}: <b>${Number(p.value).toLocaleString('zh-CN')} ${props.unit}</b>`
      }
    },
    xAxis: {
      type: 'category',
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
      name: props.title || '产量',
      type: 'bar',
      data: props.data.map(d => d.value),
      barWidth: '52%',
      itemStyle: {
        borderRadius: [6, 6, 0, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: props.color },
          { offset: 1, color: props.color + 'AA' }
        ])
      },
      emphasis: {
        itemStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#B8553D' },
            { offset: 1, color: '#B8553DAA' }
          ])
        }
      }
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
.bar-chart { width: 100%; height: 320px; }
</style>
