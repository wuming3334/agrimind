<template>
  <div class="dashboard">
    <div class="dashboard-head">
      <span class="agri-eyebrow">
        <Sprout :size="14" /> {{ todayText }}
      </span>
      <div class="dashboard-head__right">
        <el-select
          v-model="selectedFarmId"
          class="farm-select"
          placeholder="选择农场"
          size="small"
          @change="handleFarmChange"
        >
          <el-option
            v-for="f in farms"
            :key="f.id"
            :label="f.name"
            :value="f.id"
          >
            <span style="float:left">{{ f.name }}</span>
            <span
              style="float:right;color:var(--agri-text-muted);font-size:12px;"
            >
              {{ f.longitude ? '已定位' : '未定位' }}
            </span>
          </el-option>
        </el-select>
        <WeatherWidget :farm="selectedFarm" />
      </div>
    </div>
    <h1 class="agri-page-title">今日长势</h1>
    <p class="agri-page-subtitle">一眼看清你的农场数据,需要做点什么就开个新条目吧</p>

    <!-- 田园风光轮播 -->
    <LandscapeCarousel :images="landscapeImages" />

    <!-- 农事提醒 -->
    <ReminderCard />

    <!-- Bento Grid 概览 -->
    <div class="bento">
      <div class="bento-card bento-card--main agri-stagger" @click="$router.push('/farm/list')">
        <div class="card-eyebrow">
          <Wheat :size="14" /> 我的农场
        </div>
        <div class="stat-row">
          <div class="stat-num">{{ summary.farmCount ?? '-' }}</div>
          <div class="stat-unit">个</div>
        </div>
        <div class="stat-hint">查看全部农场 →</div>
      </div>

      <div class="bento-card agri-stagger" @click="$router.push('/farm/records')">
        <div class="card-eyebrow">
          <ListChecks :size="14" /> 种植记录
        </div>
        <div class="stat-row">
          <div class="stat-num">{{ summary.recordCount ?? '-' }}</div>
          <div class="stat-unit">条</div>
        </div>
      </div>

      <div class="bento-card agri-stagger" @click="$router.push('/farm/list')">
        <div class="card-eyebrow">
          <Sprout :size="14" /> 作物档案
        </div>
        <div class="stat-row">
          <div class="stat-num">{{ summary.cropCount ?? '-' }}</div>
          <div class="stat-unit">种</div>
        </div>
      </div>

      <div class="bento-card agri-stagger" @click="$router.push('/ai/chat')">
        <div class="card-eyebrow">
          <MessageCircle :size="14" /> AI 对话
        </div>
        <div class="stat-row">
          <div class="stat-num">{{ summary.sessionCount ?? '-' }}</div>
          <div class="stat-unit">次</div>
        </div>
      </div>
    </div>

    <!-- 双栏: 产量趋势 + 最近对话 -->
    <div class="dual">
      <div class="card trend-card agri-fade-in">
        <div class="card-head">
          <div>
            <div class="card-eyebrow">
              <TrendingUp :size="14" /> 近 6 月产量趋势
            </div>
            <h3 class="card-title">每月份的产出</h3>
          </div>
        </div>
        <BarChart
          v-if="trendData.length"
          :data="trendData"
          unit="kg"
          color="#6B7A4F"
        />
        <EmptyState
          v-else
          :icon="BarChart3"
          title="暂无产量数据"
          desc="创建种植记录后,这里会自动统计每月产量"
        />
      </div>

      <div class="card recent-card agri-fade-in">
        <div class="card-head">
          <div>
            <div class="card-eyebrow">
              <MessageCircle :size="14" /> 最近对话
            </div>
            <h3 class="card-title">和 AI 聊了什么</h3>
          </div>
          <el-button text @click="$router.push('/ai/chat')">查看全部</el-button>
        </div>
        <div v-if="summary.recentSessions?.length" class="recent-list">
          <div
            v-for="s in summary.recentSessions"
            :key="s.id"
            class="recent-item"
            @click="$router.push('/ai/chat')"
          >
            <MessageCircle :size="14" class="recent-ico" />
            <div class="recent-body">
              <div class="recent-title">{{ s.title }}</div>
              <div class="recent-time">{{ fmtDateTime(s.updateTime) }}</div>
            </div>
            <ChevronRight :size="14" />
          </div>
        </div>
        <EmptyState
          v-else
          :icon="MessageCircle"
          title="还没和 AI 聊过"
          desc="问问农事问题,AI 会给你专业的建议"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import {
  Sprout, Wheat, ListChecks, MessageCircle, TrendingUp, ChevronRight, BarChart3
} from 'lucide-vue-next'
import { getSummary } from '@/api/dashboard'
import { listFarms } from '@/api/farm'
import { fmtDateTime } from '@/utils/format'
import BarChart from '@/components/BarChart.vue'
import EmptyState from '@/components/EmptyState.vue'
import LandscapeCarousel from '@/components/LandscapeCarousel.vue'
import ReminderCard from '@/components/ReminderCard.vue'
import WeatherWidget from '@/components/WeatherWidget.vue'

const landscapeImages = [
  'https://images.unsplash.com/photo-1500382017468-9049fed747ef?w=1600&q=80',
  'https://images.unsplash.com/photo-1574943320219-553eb213f72d?w=1600&q=80',
  'https://images.unsplash.com/photo-1464226184884-fa280b87c399?w=1600&q=80',
  'https://images.unsplash.com/photo-1592982537447-6f2a6a0c7c18?w=1600&q=80'
]

const summary = ref({})
const farms = ref([])
const selectedFarmId = ref(null)

const selectedFarm = computed(() =>
  farms.value.find(f => f.id === selectedFarmId.value) || null
)

const trendData = computed(() =>
  (summary.value.yieldTrend || []).map(t => ({
    label: t.month,
    value: Number(t.totalYield || 0)
  }))
)

const todayText = computed(() => {
  const d = new Date()
  const w = ['日','一','二','三','四','五','六'][d.getDay()]
  return `今天是 ${d.getMonth() + 1} 月 ${d.getDate()} 日 · 星期${w}`
})

const FARM_KEY = 'agrimind:dashboard:selectedFarmId'

function handleFarmChange(id) {
  localStorage.setItem(FARM_KEY, String(id))
}

async function fetchFarms() {
  try {
    const { data } = await listFarms()
    farms.value = data || []
    // 恢复选择: 优先 localStorage, 否则取第一个
    const saved = Number(localStorage.getItem(FARM_KEY))
    const exists = farms.value.some(f => f.id === saved)
    if (exists) {
      selectedFarmId.value = saved
    } else if (farms.value.length) {
      selectedFarmId.value = farms.value[0].id
      localStorage.setItem(FARM_KEY, String(farms.value[0].id))
    } else {
      selectedFarmId.value = null
    }
  } catch (e) {}
}

onMounted(async () => {
  await fetchFarms()
  try {
    const { data } = await getSummary()
    summary.value = data
  } catch (e) {}
})
</script>

<style scoped lang="scss">
.dashboard { padding-bottom: 32px; }

.dashboard-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 4px;
}
.dashboard-head__right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.farm-select {
  width: 180px;
  :deep(.el-input__wrapper) {
    background: var(--agri-cream);
    box-shadow: 0 0 0 1px var(--agri-border) inset;
  }
  :deep(.el-input__wrapper:hover) {
    box-shadow: 0 0 0 1px var(--agri-olive) inset;
  }
}

.bento {
  display: grid;
  grid-template-columns: 2fr 1fr 1fr 1fr;
  gap: 16px;
  margin-bottom: 24px;
}
@media (max-width: 1100px) {
  .bento { grid-template-columns: 1fr 1fr; }
}
.bento-card {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  padding: 24px;
  cursor: pointer;
  transition: transform .25s, box-shadow .25s;
  position: relative;
  overflow: hidden;
  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--agri-shadow-md);
  }
  &--main {
    background: linear-gradient(135deg, var(--agri-olive-dk) 0%, var(--agri-olive) 100%);
    color: var(--agri-cream);
    .card-eyebrow, .stat-hint { color: rgba(245, 239, 224, 0.7); }
    .stat-num { color: var(--agri-cream); }
    .stat-unit { color: rgba(245, 239, 224, 0.5); }
  }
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
  margin-bottom: 16px;
}
.stat-row {
  display: flex;
  align-items: baseline;
  gap: 6px;
}
.stat-num {
  font-family: var(--agri-font-display);
  font-size: 48px;
  font-weight: 700;
  color: var(--agri-olive-dk);
  line-height: 1;
  letter-spacing: -0.03em;
}
.stat-unit {
  font-size: 14px;
  color: var(--agri-text-muted);
}
.stat-hint {
  margin-top: 16px;
  font-size: 13px;
  color: var(--agri-text-muted);
}

.dual {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 16px;
}
@media (max-width: 1100px) {
  .dual { grid-template-columns: 1fr; }
}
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
.card-title {
  font-family: var(--agri-font-display);
  font-size: 20px;
  font-weight: 700;
  color: var(--agri-text);
}
.recent-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 8px;
}
.recent-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: var(--agri-radius-sm);
  cursor: pointer;
  transition: background .15s;
  &:hover { background: var(--agri-beige); }
}
.recent-ico {
  color: var(--agri-olive);
  flex-shrink: 0;
}
.recent-body {
  flex: 1;
  min-width: 0;
}
.recent-title {
  font-size: 14px;
  font-weight: 500;
  color: var(--agri-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.recent-time {
  font-size: 12px;
  color: var(--agri-text-muted);
  margin-top: 2px;
}
</style>
