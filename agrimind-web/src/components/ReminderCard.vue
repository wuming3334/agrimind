<template>
  <div v-if="visible" class="reminder-card agri-fade-in">
    <div class="reminder-head">
      <span class="agri-eyebrow">
        <Bell :size="14" /> 今日农事提醒
      </span>
      <span class="reminder-count">{{ list.length }} 项</span>
    </div>
    <div class="reminder-list">
      <div
        v-for="r in shown"
        :key="r.recordId"
        class="reminder-item"
      >
        <div class="reminder-bar" :class="barClass(r.phase)"></div>
        <div class="reminder-body">
          <div class="reminder-title">
            <Sprout :size="14" class="text-olive" />
            <span class="crop-name">{{ r.cropName || '作物' }}</span>
            <span class="farm-name">· {{ r.farmName }}</span>
            <el-tag size="small" :type="tagType(r.phase)" effect="plain" class="phase-tag">
              {{ r.phase }}
            </el-tag>
          </div>
          <div class="reminder-meta">
            种植 {{ r.plantingDate }} · 已 {{ r.daysPassed }} 天
            <span v-if="r.plantingArea"> · {{ r.plantingArea }} 亩</span>
          </div>
          <div class="reminder-advice">{{ r.advice }}</div>
          <el-progress
            :percentage="Math.round((r.phaseProgress || 0) * 100)"
            :stroke-width="3"
            :show-text="false"
            :color="progressColor(r.phase)"
            class="reminder-progress"
          />
        </div>
      </div>
    </div>
    <div v-if="list.length > max" class="reminder-more">
      还有 {{ list.length - max }} 项未显示, 去 <a @click="$router.push('/farm/records')">种植记录</a> 查看全部
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Bell, Sprout } from 'lucide-vue-next'
import { getReminders } from '@/api/farm'

const list = ref([])
const max = 5

const visible = computed(() => list.value.length > 0)
const shown = computed(() => list.value.slice(0, max))

const barClass = (phase) => {
  if (phase === '苗期') return 'bar-seedling'
  if (phase === '营养生长期') return 'bar-growing'
  if (phase === '结果期') return 'bar-fruiting'
  if (phase === '采收期') return 'bar-harvest'
  return 'bar-overdue'
}

const tagType = (phase) => {
  if (phase === '苗期') return 'success'
  if (phase === '营养生长期') return 'primary'
  if (phase === '结果期') return 'warning'
  if (phase === '采收期') return 'danger'
  return 'info'
}

const progressColor = (phase) => {
  if (phase === '苗期') return '#7BA05B'
  if (phase === '营养生长期') return '#5B7A3A'
  if (phase === '结果期') return '#D49B3D'
  if (phase === '采收期') return '#B8553D'
  return '#888'
}

onMounted(async () => {
  try {
    const { data } = await getReminders()
    list.value = Array.isArray(data) ? data : []
  } catch (e) {
    list.value = []
  }
})
</script>

<style scoped lang="scss">
.reminder-card {
  background: linear-gradient(135deg, var(--agri-beige) 0%, var(--agri-cream) 100%);
  border: 1px solid var(--agri-border);
  border-left: 4px solid var(--agri-olive);
  border-radius: var(--agri-radius-md);
  padding: 18px 20px;
  margin-bottom: 20px;
  box-shadow: var(--agri-shadow-sm);
}
.reminder-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.reminder-count {
  font-size: 12px;
  color: var(--agri-text-muted);
  background: var(--agri-cream);
  padding: 2px 10px;
  border-radius: 10px;
  border: 1px solid var(--agri-border);
}
.reminder-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 12px;
}
.reminder-item {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-sm);
  padding: 12px 14px;
  display: flex;
  gap: 10px;
  position: relative;
  overflow: hidden;
}
.reminder-bar {
  width: 4px;
  flex-shrink: 0;
  border-radius: 2px;
  &.bar-seedling { background: #7BA05B; }
  &.bar-growing  { background: #5B7A3A; }
  &.bar-fruiting { background: #D49B3D; }
  &.bar-harvest  { background: #B8553D; }
  &.bar-overdue  { background: #888; }
}
.reminder-body { flex: 1; min-width: 0; }
.reminder-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--agri-text);
  margin-bottom: 4px;
  flex-wrap: wrap;
}
.text-olive { color: var(--agri-olive); }
.crop-name { color: var(--agri-olive-dk); }
.farm-name { color: var(--agri-text-muted); font-weight: 400; }
.phase-tag { margin-left: auto; }
.reminder-meta {
  font-size: 11px;
  color: var(--agri-text-muted);
  margin-bottom: 6px;
}
.reminder-advice {
  font-size: 12px;
  color: var(--agri-text-soft);
  line-height: 1.5;
  margin-bottom: 8px;
}
.reminder-progress {
  margin: 0;
}
.reminder-more {
  margin-top: 12px;
  text-align: center;
  font-size: 12px;
  color: var(--agri-text-muted);
  a {
    color: var(--agri-olive);
    cursor: pointer;
    text-decoration: underline;
    &:hover { color: var(--agri-olive-dk); }
  }
}
</style>
