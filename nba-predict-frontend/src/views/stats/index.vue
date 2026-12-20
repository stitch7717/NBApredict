<template>
  <div class="stats-page">
    <h2 class="page-title">统计分析</h2>

    <!-- 模型评估 -->
    <div class="neu-card section-card">
      <div class="neu-card-header">
        <span class="title">模型评估（9 折走查式回测）</span>
      </div>

      <div v-if="modelData?.degraded" class="empty-state">
        {{ modelData.message || '模型指标暂不可用' }}
      </div>
      <template v-else-if="modelData">
        <div class="summary-grid">
          <div class="summary-item">
            <div class="sv">{{ formatPct(modelData.summary?.accuracy) }}</div>
            <div class="sl">Ridge(α=1.0) 胜率准确率</div>
          </div>
          <div class="summary-item">
            <div class="sv">{{ modelData.summary?.maeTotal ?? '-' }}</div>
            <div class="sl">总分 MAE</div>
          </div>
          <div class="summary-item">
            <div class="sv">{{ modelData.summary?.maeDiff ?? '-' }}</div>
            <div class="sl">分差 MAE</div>
          </div>
          <div class="summary-item">
            <div class="sv">{{ modelData.summary?.brier ?? '-' }}</div>
            <div class="sl">Brier 分数</div>
          </div>
          <div class="summary-item">
            <div class="sv">{{ formatPct(modelData.summary?.baselineHome) }}</div>
            <div class="sl">猜主队基线</div>
          </div>
          <div class="summary-item">
            <div class="sv">{{ formatPct(modelData.summary?.oddsBaseline) }}</div>
            <div class="sl">盘口热门基准</div>
          </div>
          <div class="summary-item">
            <div class="sv">{{ formatPct(modelData.summary?.oddsFusionAccuracy) }}</div>
            <div class="sl">市场信息消融配置（收盘线）</div>
          </div>
        </div>

        <div v-show="hasSeasons" ref="chartRef" class="trend-chart"></div>
        <div v-if="!hasSeasons" class="empty-state">暂无各赛季验证数据</div>
      </template>
    </div>

    <!-- 个人预测统计 -->
    <div class="neu-card section-card">
      <div class="neu-card-header">
        <span class="title">个人预测统计</span>
        <el-radio-group v-model="range" size="small" @change="loadPersonal">
          <el-radio-button value="7">近 7 天</el-radio-button>
          <el-radio-button value="30">近 30 天</el-radio-button>
          <el-radio-button value="all">全部</el-radio-button>
        </el-radio-group>
      </div>
      <div class="summary-grid">
        <div class="summary-item">
          <div class="sv">{{ personal.totalPredict ?? 0 }}</div>
          <div class="sl">预测场次</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ personal.settled ?? 0 }}</div>
          <div class="sl">已结算</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ personal.hitCount ?? 0 }}</div>
          <div class="sl">命中场次</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ personal.missCount ?? 0 }}</div>
          <div class="sl">未命中</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ formatPct(personal.hitRate) }}</div>
          <div class="sl">命中率</div>
        </div>
      </div>
    </div>

    <!-- 社区活跃度 -->
    <div class="neu-card section-card">
      <div class="neu-card-header">
        <span class="title">社区活跃度</span>
      </div>
      <div class="summary-grid">
        <div class="summary-item">
          <div class="sv">{{ community.todayPosts ?? 0 }}</div>
          <div class="sl">今日新帖</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ community.todayComments ?? 0 }}</div>
          <div class="sl">今日评论</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ community.todayActiveUsers ?? 0 }}</div>
          <div class="sl">今日互动用户</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ community.totalPosts ?? 0 }}</div>
          <div class="sl">累计帖子</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ community.totalComments ?? 0 }}</div>
          <div class="sl">累计评论</div>
        </div>
        <div class="summary-item">
          <div class="sv">{{ community.totalUsers ?? 0 }}</div>
          <div class="sl">注册用户</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts'
import { statsApi } from '@/api'

const modelData = ref(null)
const personal = ref({})
const community = ref({})
const range = ref('all')
const chartRef = ref(null)
let chart = null

const hasSeasons = computed(() => (modelData.value?.seasons || []).length > 0)

const formatPct = (v) => (v == null ? '-' : (Number(v) * 100).toFixed(2) + '%')

const renderChart = () => {
  if (!chartRef.value) return
  const seasons = modelData.value?.seasons || []
  if (!seasons.length) return
  if (!chart) chart = echarts.init(chartRef.value)
  chart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 24, top: 30, bottom: 40 },
    xAxis: {
      type: 'category',
      data: seasons.map(s => s.season),
      axisLabel: { color: '#B0B0B0' },
      axisLine: { lineStyle: { color: 'rgba(255,255,255,0.15)' } },
    },
    yAxis: {
      type: 'value',
      min: 55,
      max: 75,
      axisLabel: { color: '#B0B0B0', formatter: '{value}%' },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,0.08)' } },
    },
    series: [{
      name: '胜率准确率',
      type: 'bar',
      barWidth: '42%',
      data: seasons.map(s => Number((s.accuracy * 100).toFixed(2))),
      itemStyle: { color: '#6BA3D6', borderRadius: [4, 4, 0, 0] },
      label: { show: true, position: 'top', color: '#B0B0B0', formatter: '{c}%' },
    }],
  })
}

const loadModel = async () => {
  try {
    const res = await statsApi.model()
    modelData.value = res.data || null
    await nextTick()
    renderChart()
  } catch (e) {
    console.error('加载模型统计失败', e)
  }
}

const loadPersonal = async () => {
  try {
    const res = await statsApi.personal(range.value)
    personal.value = res.data || {}
  } catch (e) {
    console.error('加载个人统计失败', e)
  }
}

const loadCommunity = async () => {
  try {
    const res = await statsApi.community()
    community.value = res.data || {}
  } catch (e) {
    console.error('加载社区统计失败', e)
  }
}

const onResize = () => chart?.resize()

onMounted(() => {
  loadModel()
  loadPersonal()
  loadCommunity()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  chart?.dispose()
  chart = null
})
</script>

<style lang="scss" scoped>
.stats-page { max-width: 1100px; margin: 0 auto; }
.section-card { margin-bottom: 16px; }

.summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 14px;
  margin-top: 12px;
}
.summary-item {
  padding: 14px 16px;
  border-radius: $radius-md;
  background: $bg-elevated;
  border: 1px solid $border-dark;
  text-align: center;
}
.sv { font-size: 22px; font-weight: 800; color: $text-primary; font-variant-numeric: tabular-nums; }
.sl { font-size: 12px; color: $text-muted; margin-top: 4px; }

.trend-chart { width: 100%; height: 320px; margin-top: 18px; }
.empty-state { text-align: center; color: $text-muted; padding: 24px 0; }
</style>
