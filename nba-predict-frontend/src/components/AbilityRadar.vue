<template>
  <div ref="chartRef" class="ability-radar" :style="{ height: height + 'px' }"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  /** 维度定义：[{ name, max }]（max 为归一化参考上限，未提供 percentiles 时使用） */
  dimensions: { type: Array, default: () => [] },
  /** 与 dimensions 对齐的原始值数组 */
  values: { type: Array, default: () => [] },
  /** 与 dimensions 对齐的联盟百分位（0~100）；提供时按百分位绘图 */
  percentiles: { type: Array, default: null },
  /** 与 dimensions 对齐的联盟平均原始值（用于提示） */
  benchmarkValues: { type: Array, default: null },
  /** 与 dimensions 对齐的联盟平均百分位（默认各 50） */
  benchmarkPercentiles: { type: Array, default: null },
  /** 雷达主色（默认 NBA 蓝） */
  color: { type: String, default: '#1d428a' },
  height: { type: Number, default: 280 },
})

const chartRef = ref(null)
let chart = null

const clamp = (v, min, max) => Math.min(Math.max(Number(v) || 0, min), max)

function render() {
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)

  const dims = props.dimensions || []
  const usePercentile = Array.isArray(props.percentiles) && props.percentiles.length === dims.length
  const current = usePercentile
    ? props.percentiles.map(v => clamp(v, 0, 100))
    : props.values.map((v, i) => {
        const max = dims[i]?.max || 1
        return (clamp(v, 0, max) / max) * 100
      })

  const seriesData = [
    {
      name: '当前',
      value: current,
      symbol: 'circle',
      symbolSize: 5,
      lineStyle: { color: props.color, width: 2 },
      itemStyle: { color: props.color },
      areaStyle: { color: props.color, opacity: 0.22 },
      label: {
        show: true,
        color: '#DDE3EA',
        fontSize: 10,
        formatter: (p) => `${Math.round(p.value)}%`,
      },
    },
  ]

  if (Array.isArray(props.benchmarkValues) || Array.isArray(props.benchmarkPercentiles)) {
    const bench = Array.isArray(props.benchmarkPercentiles) && props.benchmarkPercentiles.length === dims.length
      ? props.benchmarkPercentiles.map(v => clamp(v, 0, 100))
      : dims.map(() => 50)
    seriesData.push({
      name: '联盟平均',
      value: bench,
      symbol: 'none',
      lineStyle: { color: '#8A8F98', width: 1.5, type: 'dashed' },
      itemStyle: { color: '#8A8F98' },
      areaStyle: { opacity: 0.04, color: '#8A8F98' },
    })
  }

  chart.setOption({
    legend: seriesData.length > 1
      ? {
          top: 0,
          right: 0,
          textStyle: { color: '#B0B0B0', fontSize: 11 },
          itemWidth: 12,
          itemHeight: 8,
        }
      : { show: false },
    tooltip: {
      trigger: 'item',
      formatter: (params) => {
        const idx = params.dataIndex != null ? params.dataIndex : 0
        const lines = dims.map((d, i) => {
          const pct = params.value?.[i]
          const raw = params.seriesName === '联盟平均'
            ? (props.benchmarkValues?.[i])
            : (props.values?.[i])
          const rawText = raw != null ? `（${formatRaw(raw)}）` : ''
          return `${d.name}：${pct != null ? Math.round(pct) + '%' : '-'}${rawText}`
        })
        return `<b>${params.seriesName || '当前'}</b><br/>${lines.join('<br/>')}`
      },
    },
    radar: {
      indicator: dims.map((d) => ({ name: d.name, max: 100 })),
      radius: '62%',
      center: ['50%', '54%'],
      axisName: { color: '#B0B0B0', fontSize: 12 },
      splitLine: { lineStyle: { color: 'rgba(255, 255, 255, 0.08)' } },
      splitArea: { areaStyle: { color: ['transparent'] } },
      axisLine: { lineStyle: { color: 'rgba(255, 255, 255, 0.12)' } },
    },
    series: [{
      type: 'radar',
      data: seriesData,
    }],
  })
}

function formatRaw(v) {
  const n = Number(v)
  if (!Number.isFinite(n)) return '-'
  if (Math.abs(n) < 1) return n.toFixed(3)
  return n.toFixed(1)
}

function resize() {
  chart?.resize()
}

onMounted(() => {
  render()
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  chart?.dispose()
  chart = null
})

watch(
  () => [props.dimensions, props.values, props.percentiles, props.benchmarkValues, props.benchmarkPercentiles],
  () => render(),
  { deep: true },
)
</script>

<style lang="scss" scoped>
.ability-radar {
  width: 100%;
}
</style>
