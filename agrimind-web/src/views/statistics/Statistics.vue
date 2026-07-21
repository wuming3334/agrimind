<template>
  <div class="statistics-page">
    <!-- 顶部标题 + 农场筛选 -->
    <div class="head-row">
      <div>
        <span class="agri-eyebrow">
          <BarChart3 :size="14" /> 数据看板
        </span>
        <h1 class="agri-page-title">农场数据全景</h1>
        <p class="agri-page-subtitle">产量、面积与趋势一目了然</p>
      </div>
      <el-select
        v-model="farmId"
        placeholder="全部农场"
        clearable
        style="width: 220px"
        @change="fetchAll"
      >
        <el-option v-for="f in farms" :key="f.id" :label="f.name" :value="f.id" />
      </el-select>
    </div>

    <!-- KPI 总览 -->
    <div class="kpi-row agri-fade-in">
      <div class="kpi-card kpi-card--olive">
        <div class="kpi-icon">
          <TrendingUp :size="18" />
        </div>
        <div class="kpi-meta">
          <div class="kpi-label">总产量</div>
          <div class="kpi-value">
            {{ fmtNumber(totalYield) }} <span class="kpi-unit">kg</span>
          </div>
        </div>
      </div>

      <div class="kpi-card kpi-card--clay">
        <div class="kpi-icon">
          <Maximize :size="18" />
        </div>
        <div class="kpi-meta">
          <div class="kpi-label">种植面积</div>
          <div class="kpi-value">
            {{ fmtNumber(totalArea) }} <span class="kpi-unit">亩</span>
          </div>
        </div>
      </div>

      <div class="kpi-card kpi-card--gold">
        <div class="kpi-icon">
          <Sprout :size="18" />
        </div>
        <div class="kpi-meta">
          <div class="kpi-label">作物种类</div>
          <div class="kpi-value">
            {{ cropCount }} <span class="kpi-unit">种</span>
          </div>
        </div>
      </div>

      <div class="kpi-card kpi-card--info">
        <div class="kpi-icon">
          <BarChart3 :size="18" />
        </div>
        <div class="kpi-meta">
          <div class="kpi-label">单位产量</div>
          <div class="kpi-value">
            {{ totalArea > 0 ? fmtNumber(totalYield / totalArea) : '-' }}
            <span class="kpi-unit">kg/亩</span>
          </div>
        </div>
      </div>
    </div>

    <!-- Bento 主体 -->
    <div class="bento-grid">
      <!-- 产量柱状图(大块) -->
      <div class="card chart-card chart-card--main agri-fade-in">
        <div class="card-head">
          <div>
            <div class="card-eyebrow">
              <BarChart3 :size="14" /> 产量统计
            </div>
            <h3 class="card-title">各作物产量</h3>
          </div>
          <span class="card-tag">{{ yieldData.length }} 项</span>
        </div>
        <BarChart
          v-if="yieldData.length"
          :data="yieldData"
          unit="kg"
          color="#6B7A4F"
        />
        <EmptyState
          v-else
          :icon="BarChart3"
          title="暂无产量数据"
          desc="创建含实际产量的种植记录后,这里会自动统计"
        />
      </div>

      <!-- Top 5 作物榜单 -->
      <div class="card rank-card agri-fade-in">
        <div class="card-head">
          <div>
            <div class="card-eyebrow">
              <Crown :size="14" /> 产量榜单
            </div>
            <h3 class="card-title">Top 5 作物</h3>
          </div>
        </div>
        <div v-if="topCrops.length" class="rank-list">
          <div
            v-for="(c, i) in topCrops"
            :key="c.label"
            class="rank-item"
            :class="`rank-item--${i + 1}`"
          >
            <div class="rank-no">{{ i + 1 }}</div>
            <div class="rank-body">
              <div class="rank-label">{{ c.label }}</div>
              <div class="rank-bar">
                <div
                  class="rank-bar-inner"
                  :style="{ width: barWidth(c.value) + '%' }"
                ></div>
              </div>
            </div>
            <div class="rank-value">{{ fmtNumber(c.value) }} kg</div>
          </div>
        </div>
        <EmptyState
          v-else
          :icon="Crown"
          title="暂无榜单"
          desc="有产量数据后会自动排名"
        />
      </div>

      <!-- 面积环形图 -->
      <div class="card chart-card agri-fade-in">
        <div class="card-head">
          <div>
            <div class="card-eyebrow">
              <PieChartIcon :size="14" /> 面积分布
            </div>
            <h3 class="card-title">作物种植面积</h3>
          </div>
        </div>
        <PieChart
          v-if="areaData.some(d => d.value > 0)"
          :data="areaData"
          unit="亩"
        />
        <EmptyState
          v-else
          :icon="PieChartIcon"
          title="暂无面积数据"
          desc="种植记录中填写面积后,这里会展示分布"
        />
      </div>

      <!-- 产量趋势折线 -->
      <div class="card chart-card chart-card--wide agri-fade-in">
        <div class="card-head">
          <div>
            <div class="card-eyebrow">
              <TrendingUp :size="14" /> 产量趋势
            </div>
            <h3 class="card-title">近 6 月每月产量</h3>
          </div>
          <span class="card-tag">{{ trendData.length }} 月</span>
        </div>
        <LineChart
          v-if="trendData.length"
          :data="trendData"
          unit="kg"
          color="#B8553D"
        />
        <EmptyState
          v-else
          :icon="TrendingUp"
          title="暂无趋势数据"
          desc="种植记录累积后会展示每月产量趋势"
        />
      </div>
    </div>

    <!-- 明细表 -->
    <div class="card detail-card agri-fade-in">
      <div class="card-head">
        <div>
          <div class="card-eyebrow">
            <ListChecks :size="14" /> 明细列表
          </div>
          <h3 class="card-title">各作物的产量与面积</h3>
        </div>
        <span class="card-tag">{{ detailData.length }} 条</span>
      </div>
      <el-table v-if="detailData.length" :data="detailData" stripe class="table">
        <el-table-column prop="cropName" label="作物" />
        <el-table-column label="总产量(kg)">
          <template #default="{ row }">
            <span class="num">{{ fmtNumber(row.totalYield) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="种植面积(亩)">
          <template #default="{ row }">
            <span class="num">{{ fmtNumber(row.totalArea) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="单位产量(kg/亩)">
          <template #default="{ row }">
            <span class="num-strong">
              {{ row.totalArea > 0 ? fmtNumber(row.totalYield / row.totalArea) : '-' }}
            </span>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState
        v-else
        :icon="ListChecks"
        title="暂无数据"
        desc="添加种植记录后,这里会展示数据明细"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  BarChart3, PieChart as PieChartIcon, TrendingUp, ListChecks,
  Maximize, Sprout, Crown
} from 'lucide-vue-next'
import { getYield, getArea } from '@/api/statistics'
import { getSummary } from '@/api/dashboard'
import { listFarms } from '@/api/farm'
import { fmtNumber } from '@/utils/format'
import BarChart from '@/components/BarChart.vue'
import PieChart from '@/components/PieChart.vue'
import LineChart from '@/components/LineChart.vue'
import EmptyState from '@/components/EmptyState.vue'

const farms = ref([])
const farmId = ref(null)
const yieldList = ref([])
const areaList = ref([])
const summary = ref({})

const yieldData = computed(() =>
  yieldList.value.map(d => ({ label: d.cropName || '未命名', value: Number(d.totalYield || 0) }))
)
const areaData = computed(() =>
  areaList.value.map(d => ({ label: d.cropName || '未命名', value: Number(d.totalArea || 0) }))
)
const trendData = computed(() =>
  (summary.value.yieldTrend || []).map(t => ({
    label: t.month,
    value: Number(t.totalYield || 0)
  }))
)
const topCrops = computed(() =>
  [...yieldData.value].sort((a, b) => b.value - a.value).slice(0, 5)
)

// KPI 派生指标
const totalYield = computed(() =>
  yieldList.value.reduce((s, d) => s + Number(d.totalYield || 0), 0)
)
const totalArea = computed(() =>
  areaList.value.reduce((s, d) => s + Number(d.totalArea || 0), 0)
)
const cropCount = computed(() => {
  const names = new Set()
  yieldList.value.forEach(d => names.add(d.cropName))
  areaList.value.forEach(d => names.add(d.cropName))
  return names.size
})

// 榜单条形宽度比例
const maxCropValue = computed(() =>
  topCrops.value.length ? Math.max(...topCrops.value.map(c => c.value), 1) : 1
)
const barWidth = (v) => Math.max(8, Math.round((v / maxCropValue.value) * 100))

const detailData = computed(() => {
  const map = new Map()
  for (const y of yieldList.value) {
    map.set(y.cropName, { cropName: y.cropName, totalYield: Number(y.totalYield || 0), totalArea: 0 })
  }
  for (const a of areaList.value) {
    if (map.has(a.cropName)) {
      map.get(a.cropName).totalArea = Number(a.totalArea || 0)
    } else {
      map.set(a.cropName, { cropName: a.cropName, totalYield: 0, totalArea: Number(a.totalArea || 0) })
    }
  }
  return Array.from(map.values())
})

const fetchAll = async () => {
  try {
    const [y, a] = await Promise.all([
      getYield(farmId.value),
      getArea(farmId.value)
    ])
    yieldList.value = y.data
    areaList.value = a.data
    // 趋势数据复用仪表盘 summary(当前用户全局, 不区分农场)
    if (!farmId.value) {
      const { data } = await getSummary()
      summary.value = data
    } else {
      summary.value = {}
    }
  } catch (e) {}
}

onMounted(async () => {
  try {
    const { data } = await listFarms()
    farms.value = data
  } catch (e) {}
  fetchAll()
})
</script>

<style scoped lang="scss">
.statistics-page { padding-bottom: 32px; }
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 24px;
}

/* KPI 卡片 */
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 20px;
}
@media (max-width: 1100px) {
  .kpi-row { grid-template-columns: repeat(2, 1fr); }
}
.kpi-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px 22px;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  position: relative;
  overflow: hidden;
  transition: transform .25s, box-shadow .25s;
  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--agri-shadow-md);
  }
  &::before {
    content: '';
    position: absolute;
    inset: 0 auto 0 0;
    width: 4px;
    background: var(--accent, var(--agri-olive));
  }
  &--olive { --accent: var(--agri-olive); }
  &--clay  { --accent: var(--agri-clay); }
  &--gold  { --accent: #C89B3D; }
  &--info  { --accent: #6B7A8F; }
}
.kpi-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  color: var(--accent, var(--agri-olive));
  background: color-mix(in srgb, var(--accent, var(--agri-olive)) 12%, transparent);
}
.kpi-label {
  font-size: 12px;
  color: var(--agri-text-muted);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  margin-bottom: 4px;
}
.kpi-value {
  font-family: var(--agri-font-display);
  font-size: 28px;
  font-weight: 700;
  color: var(--agri-text);
  line-height: 1;
  letter-spacing: -0.02em;
}
.kpi-unit {
  font-family: var(--agri-font-body);
  font-size: 13px;
  font-weight: 500;
  color: var(--agri-text-muted);
  margin-left: 2px;
}

/* Bento 主体网格 */
.bento-grid {
  display: grid;
  grid-template-columns: 2fr 1fr;
  grid-template-rows: auto auto;
  gap: 16px;
  margin-bottom: 16px;
}
.chart-card--main { grid-column: 1; grid-row: 1; }
.rank-card     { grid-column: 2; grid-row: 1 / span 2; }
.chart-card:not(.chart-card--main):not(.chart-card--wide) {
  grid-column: 1; grid-row: 2;
}
.chart-card--wide { grid-column: 2; grid-row: 2; }
@media (max-width: 1100px) {
  .bento-grid { grid-template-columns: 1fr; }
  .chart-card--main, .rank-card, .chart-card, .chart-card--wide {
    grid-column: 1 !important; grid-row: auto !important;
  }
}

/* 卡片通用 */
.card {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  padding: 24px;
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}
.card-eyebrow {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 500;
  color: var(--agri-text-muted);
  letter-spacing: 0.05em;
  text-transform: uppercase;
  margin-bottom: 6px;
}
.card-title {
  font-family: var(--agri-font-display);
  font-size: 20px;
  font-weight: 700;
  color: var(--agri-text);
}
.card-tag {
  font-size: 12px;
  color: var(--agri-text-muted);
  background: var(--agri-beige);
  padding: 4px 10px;
  border-radius: var(--agri-radius-pill);
}

/* Top 榜单 */
.rank-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 4px;
}
.rank-item {
  display: flex;
  align-items: center;
  gap: 12px;
}
.rank-no {
  flex-shrink: 0;
  width: 28px;
  height: 28px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  font-family: var(--agri-font-display);
  font-weight: 700;
  font-size: 14px;
  color: var(--agri-cream);
  background: var(--agri-stone);
}
.rank-item--1 .rank-no { background: #C89B3D; box-shadow: 0 4px 10px rgba(200, 155, 61, 0.3); }
.rank-item--2 .rank-no { background: #8E8E8E; }
.rank-item--3 .rank-no { background: #B07855; }
.rank-item--4 .rank-no,
.rank-item--5 .rank-no { background: var(--agri-olive-lt); color: var(--agri-cream); }
.rank-body {
  flex: 1;
  min-width: 0;
}
.rank-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--agri-text);
  margin-bottom: 6px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.rank-bar {
  height: 6px;
  background: var(--agri-beige-dk);
  border-radius: 3px;
  overflow: hidden;
}
.rank-bar-inner {
  height: 100%;
  background: linear-gradient(90deg, var(--agri-olive) 0%, var(--agri-olive-lt) 100%);
  border-radius: 3px;
  transition: width .5s ease;
}
.rank-item--1 .rank-bar-inner {
  background: linear-gradient(90deg, #C89B3D 0%, #E0B85C 100%);
}
.rank-value {
  font-family: var(--agri-font-body);
  font-size: 13px;
  font-weight: 600;
  color: var(--agri-olive-dk);
  flex-shrink: 0;
}

/* 明细表 */
.detail-card { margin-top: 0; }
.table { background: var(--agri-cream); }
.num {
  color: var(--agri-text-soft);
  font-family: var(--agri-font-body);
}
.num-strong {
  color: var(--agri-olive-dk);
  font-weight: 700;
}
</style>
