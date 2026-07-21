<template>
  <div ref="chartRef" class="pie-chart"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  data: { type: Array, default: () => [] }, // [{ label, value }]
  title: { type: String, default: '' },
  unit: { type: String, default: '' }
})

const chartRef = ref(null)
let chart = null

const palette = ['#6B7A4F', '#B8553D', '#C89B3D', '#8FA670', '#A89B7E', '#6B7A8F', '#3A2E1F']

const render = () => {
  if (!chart) return
  chart.setOption({
    color: palette,
    tooltip: {
      trigger: 'item',
      backgroundColor: 'rgba(58, 46, 31, 0.92)',
      borderColor: 'transparent',
      textStyle: { color: '#F5EFE0', fontSize: 13 },
      formatter: (p) => `${p.name}<br/>${p.seriesName}: <b>${Number(p.value).toLocaleString('zh-CN')} ${props.unit}</b> (${p.percent}%)`
    },
    legend: {
      orient: 'vertical',
      right: '5%',
      top: 'center',
      textStyle: { color: '#6B5E4A', fontSize: 13 },
      itemWidth: 12,
      itemHeight: 12,
      itemGap: 12
    },
    series: [{
      name: props.title || '面积',
      type: 'pie',
      radius: ['45%', '72%'],
      center: ['38%', '50%'],
      avoidLabelOverlap: true,
      itemStyle: {
        borderRadius: 6,
        borderColor: '#FFFCF5',
        borderWidth: 3
      },
      label: {
        show: true,
        formatter: '{b}\n{d}%',
        color: '#3A2E1F',
        fontSize: 12
      },
      labelLine: {
        length: 12,
        length2: 8,
        lineStyle: { color: '#A89B7E' }
      },
      data: props.data.map(d => ({ name: d.label, value: d.value }))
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
.pie-chart { width: 100%; height: 320px; }
</style>
