<template>
  <div class="shooting-court" @mouseleave="leaveZone">
    <svg viewBox="-6 -6 512 484" class="court-svg">
      <defs>
        <clipPath id="inside-three-clip">
          <!-- 三分线内区域：底角直线 + 三分弧 -->
          <path d="M 30 460 L 30 318 A 237.5 237.5 0 0 1 470 318 L 470 460 Z" />
        </clipPath>
      </defs>

      <!-- ============ 分区填充（按 NBA 标准尺寸 10px=1ft；篮筐中心距底线 5.25ft） ============ -->
      <!-- 三分线外（底色） -->
      <rect
        x="0" y="0" width="500" height="460"
        :fill="colorFor(zonePct('3p'))" class="zone"
        @mousemove="hoverZone($event, '三分线外 (3P+)', '3p')"
      />

      <!-- 三分线内：5 个距离段的同心弧带 -->
      <g clip-path="url(#inside-three-clip)">
        <!-- 16ft ~ 三分线 -->
        <rect
          x="0" y="0" width="500" height="460"
          :fill="colorFor(zonePct('16_3p'))" class="zone"
          @mousemove="hoverZone($event, '长两分 (16ft-3P)', '16_3p')"
        />
        <!-- 10-16ft -->
        <circle
          cx="250" cy="407.5" r="160"
          :fill="colorFor(zonePct('10_16'))" class="zone"
          @mousemove="hoverZone($event, '中距离 (10-16ft)', '10_16')"
        />
        <!-- 3-10ft -->
        <circle
          cx="250" cy="407.5" r="100"
          :fill="colorFor(zonePct('3_10'))" class="zone"
          @mousemove="hoverZone($event, '中距离 (3-10ft)', '3_10')"
        />
        <!-- 0-3ft 篮下 -->
        <circle
          cx="250" cy="407.5" r="30"
          :fill="colorFor(zonePct('at_rim'))" class="zone"
          @mousemove="hoverZone($event, '篮下 (0-3ft)', 'at_rim')"
        />
      </g>

      <!-- ============ 球场线条（NBA 标准几何） ============ -->
      <g stroke="rgba(255,255,255,0.5)" stroke-width="2" fill="none">
        <!-- 边界 -->
        <rect x="0" y="0" width="500" height="460" />
        <!-- 三分线：底角直线 + 弧线（半径 23.75ft，底角距边线 22ft） -->
        <line x1="30" y1="460" x2="30" y2="318" />
        <line x1="470" y1="460" x2="470" y2="318" />
        <path d="M 30 318 A 237.5 237.5 0 0 1 470 318" />
        <!-- 油漆区 16ft × 19ft -->
        <rect x="170" y="270" width="160" height="190" />
        <!-- 罚球圈 半径 6ft -->
        <circle cx="250" cy="270" r="60" />
        <!-- 合理冲撞区弧线（半径 4ft） -->
        <path d="M 210 407.5 A 40 40 0 0 1 290 407.5" />
        <!-- 篮板（距底线 4ft）与篮筐（距底线 5.25ft） -->
        <line x1="220" y1="420" x2="280" y2="420" stroke-width="4" />
        <circle cx="250" cy="407.5" r="7.5" stroke="#E97451" stroke-width="2.5" />
      </g>

      <!-- ============ 数值标签 ============ -->
      <g font-size="14" font-weight="700">
        <text x="250" y="400" text-anchor="middle" :fill="textColor(zonePct('at_rim'))">{{ fmt(zonePct('at_rim')) }}</text>
        <text x="250" y="350" text-anchor="middle" :fill="textColor(zonePct('3_10'))">{{ fmt(zonePct('3_10')) }}</text>
        <text x="140" y="375" text-anchor="middle" :fill="textColor(zonePct('10_16'))">{{ fmt(zonePct('10_16')) }}</text>
        <text x="360" y="375" text-anchor="middle" :fill="textColor(zonePct('10_16'))">{{ fmt(zonePct('10_16')) }}</text>
        <text x="92" y="265" text-anchor="middle" :fill="textColor(zonePct('16_3p'))">{{ fmt(zonePct('16_3p')) }}</text>
        <text x="250" y="215" text-anchor="middle" :fill="textColor(zonePct('16_3p'))">{{ fmt(zonePct('16_3p')) }}</text>
        <text x="408" y="265" text-anchor="middle" :fill="textColor(zonePct('16_3p'))">{{ fmt(zonePct('16_3p')) }}</text>
        <text x="250" y="115" text-anchor="middle" :fill="textColor(zonePct('3p'))">{{ fmt(zonePct('3p')) }}</text>
        <text x="72" y="215" text-anchor="middle" :fill="textColor(zonePct('3p'))">{{ fmt(zonePct('3p')) }}</text>
        <text x="428" y="215" text-anchor="middle" :fill="textColor(zonePct('3p'))">{{ fmt(zonePct('3p')) }}</text>
      </g>
    </svg>

    <!-- 悬浮提示 -->
    <div v-if="hover" class="court-tooltip" :style="{ left: hover.x + 'px', top: hover.y + 'px' }">
      <span class="tip-name">{{ hover.name }}</span>
      <span class="tip-value">{{ fmt(hover.value) }}</span>
      <span v-if="hover.attempts" class="tip-attempts">{{ hover.attempts }}</span>
    </div>

    <!-- 图例：低 → 高 -->
    <div class="court-legend">
      <span class="legend-label">低</span>
      <span
        v-for="c in RAMP"
        :key="c"
        class="legend-cell"
        :style="{ background: c }"
      ></span>
      <span class="legend-label">高</span>
    </div>

    <div class="court-caption">
      整体命中率 {{ fmt(fgPct) }} · 三分 {{ fmt(threePct) }} · 罚球 {{ fmt(ftPct) }} · 真实命中率 {{ fmt(tsPct) }}
      <span v-if="!hasRealZones">（暂无分距离段数据，按整体 / 三分命中率近似显示）</span>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'

const props = defineProps({
  /** 真实逐区数据：[{ zone, fg_made, fg_attempted, fg_percentage }]，缺省时用近似值 */
  zones: { type: Array, default: () => [] },
  /** 整体命中率（小数，近似回退用） */
  fgPct: { type: Number, default: 0 },
  /** 三分命中率（小数，近似回退用） */
  threePct: { type: Number, default: 0 },
  /** 罚球命中率（小数，仅用于说明文字） */
  ftPct: { type: Number, default: 0 },
  /** 真实命中率（小数，仅用于说明文字） */
  tsPct: { type: Number, default: 0 },
})

// 单色阶（浅蓝 → 深蓝），按命中率分 5 档
const RAMP = ['#B9C9E6', '#8BA3CC', '#5D7DB3', '#2F569A', '#0F2047']

const hover = ref(null)

const zoneMap = computed(() => {
  const map = {}
  for (const z of props.zones) {
    map[z.zone] = z
  }
  return map
})

const hasRealZones = computed(() =>
  props.zones.some(z => z && Number(z.fg_attempted) > 0)
)

// 有真实数据用真实数据；否则回退近似（三分区=三分命中率，其余=整体命中率）
const zonePct = (key) => {
  const z = zoneMap.value[key]
  if (z && z.fg_attempted > 0) return z.fg_percentage
  if (key === '3p') return props.threePct
  return props.fgPct
}

const colorFor = (pct) => {
  const p = Math.min(Math.max(Number(pct) || 0, 0), 1)
  const idx = Math.min(Math.floor(p * 5), 4)
  return RAMP[idx]
}

const textColor = (pct) => ((Number(pct) || 0) >= 0.5 ? '#FFFFFF' : '#1F2329')

const fmt = (pct) => ((Number(pct) || 0) * 100).toFixed(1) + '%'

function hoverZone(e, name, zoneKey) {
  const rect = e.currentTarget.closest('svg').getBoundingClientRect()
  const z = zoneMap.value[zoneKey]
  const value = z && z.fg_attempted > 0 ? z.fg_percentage : zonePct(zoneKey)
  hover.value = {
    x: e.clientX - rect.left + 12,
    y: e.clientY - rect.top - 40,
    name,
    value,
    attempts: z && z.fg_attempted > 0 ? `${z.fg_made}/${z.fg_attempted} 次出手` : null,
  }
}

function leaveZone() {
  hover.value = null
}
</script>

<style lang="scss" scoped>
.shooting-court {
  position: relative;
  width: 100%;
}

.court-svg {
  width: 100%;
  height: auto;
  display: block;
  background: $bg-elevated;
  border-radius: $radius-md;
}

.zone {
  cursor: pointer;
  transition: opacity $transition-fast;

  &:hover {
    opacity: 0.78;
  }
}

.court-tooltip {
  position: absolute;
  pointer-events: none;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px 12px;
  background: rgba(20, 20, 22, 0.92);
  border: 1px solid $border-dark;
  border-radius: $radius-sm;
  z-index: 10;
  white-space: nowrap;

  .tip-name { font-size: 12px; color: $text-secondary; }
  .tip-value { font-size: 14px; font-weight: 700; color: $text-primary; }
  .tip-attempts { font-size: 11px; color: $text-muted; }
}

.court-legend {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-top: 8px;

  .legend-label { font-size: 11px; color: $text-muted; margin: 0 4px; }
  .legend-cell { width: 28px; height: 10px; border-radius: 2px; }
}

.court-caption {
  text-align: center;
  font-size: 11px;
  color: $text-muted;
  margin-top: 6px;
}
</style>
