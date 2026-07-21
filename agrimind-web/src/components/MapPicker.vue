<template>
  <el-dialog
    :model-value="modelValue"
    @update:model-value="$emit('update:modelValue', $event)"
    title="地图定位"
    width="720px"
    class="map-picker-dialog"
    @open="handleOpen"
  >
    <div class="picker-body">
      <!-- 顶部搜索 -->
      <div class="search-bar">
        <el-input
          v-model="keyword"
          placeholder="输入地址/POI 名称(如:北京海淀、人民广场)"
          clearable
          @keyup.enter="handleSearch"
        >
          <template #prefix><Search :size="14" /></template>
        </el-input>
        <el-button type="primary" :loading="searching" @click="handleSearch">
          搜索
        </el-button>
      </div>

      <!-- 内容区: 列表 + 地图预览 -->
      <div class="picker-content">
        <div class="poi-list">
          <div v-if="searching" class="state-tip">
            <el-icon class="is-loading"><Loading /></el-icon>
            <span>搜索中…</span>
          </div>
          <div v-else-if="pois.length === 0" class="state-tip">
            <MapPinned :size="20" />
            <span>{{ searched ? '未找到相关地点' : '请输入关键字搜索' }}</span>
          </div>
          <div
            v-else
            v-for="(p, i) in pois"
            :key="p.id || i"
            class="poi-item"
            :class="{ active: selectedKey === (p.id || String(i)) }"
            @click="selectPoi(p, i)"
            @mouseenter="hoverIndex = i"
            @mouseleave="hoverIndex = -1"
          >
            <div class="poi-name">{{ p.name }}</div>
            <div class="poi-addr">
              {{ formatAddr(p) }}
            </div>
            <div class="poi-coord">{{ formatLocation(p.location) }}</div>
          </div>
        </div>

        <div class="map-preview">
          <img v-if="mapImageUrl" :src="mapImageUrl" alt="地图预览" />
          <div v-else class="map-placeholder">
            <MapPin :size="48" />
            <p>{{ selectedPoi ? '正在加载地图…' : '选中地点后显示地图预览' }}</p>
          </div>
          <div v-if="selectedPoi" class="preview-tag">
            <MapPin :size="12" />
            <span>{{ selectedPoi.name }}</span>
          </div>
        </div>
      </div>
    </div>

    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :disabled="!selectedPoi" @click="confirm">
        确认定位
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Loading } from '@element-plus/icons-vue'
import { Search, MapPin, MapPinned } from 'lucide-vue-next'
import { searchPoi } from '@/api/weather'

const AMAP_KEY = '608edbcba208b09473fa44e3e9dc7ca4'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  // 初始位置: { longitude, latitude, address }
  initial: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue', 'pick'])

const keyword = ref('')
const pois = ref([])
const searching = ref(false)
const searched = ref(false)
const selectedPoi = ref(null)
const selectedKey = ref('')
const hoverIndex = ref(-1)

// 静态地图 URL: 优先显示 hover 项, 否则显示选中项
const mapImageUrl = computed(() => {
  const target = hoverIndex.value >= 0 ? pois.value[hoverIndex.value] : selectedPoi.value
  if (!target || !target.location) return ''
  const [lng, lat] = target.location.split(',')
  const markers = `mid,,A:${lng},${lat}`
  const params = new URLSearchParams({
    key: AMAP_KEY,
    location: `${lng},${lat}`,
    zoom: '14',
    size: '600*360',
    scale: '2',
    markers
  })
  return `https://restapi.amap.com/v3/staticmap?${params.toString()}`
})

function formatLocation(loc) {
  if (!loc) return ''
  const [lng, lat] = loc.split(',')
  return `${Number(lng).toFixed(4)}, ${Number(lat).toFixed(4)}`
}

function formatAddr(p) {
  const bits = [p.pname, p.cityname, p.adname, p.address].filter(Boolean)
  // 去重( pname 可能与 cityname 相同, 如直辖市)
  const unique = [...new Set(bits)]
  return unique.join(' · ')
}

async function handleSearch() {
  if (!keyword.value.trim()) {
    ElMessage.warning('请输入搜索关键字')
    return
  }
  searching.value = true
  searched.value = false
  selectedPoi.value = null
  selectedKey.value = ''
  try {
    pois.value = await searchPoi(keyword.value)
    searched.value = true
  } catch (e) {
    ElMessage.error(e.message || '搜索失败')
  } finally {
    searching.value = false
  }
}

function selectPoi(p, i) {
  selectedPoi.value = p
  selectedKey.value = p.id || String(i)
}

function confirm() {
  if (!selectedPoi.value) return
  const p = selectedPoi.value
  const [lng, lat] = (p.location || ',').split(',')
  emit('pick', {
    name: p.name,
    address: formatAddr(p),
    longitude: Number(lng),
    latitude: Number(lat)
  })
  emit('update:modelValue', false)
}

function handleOpen() {
  // 打开时,如果有初始位置,显示其地图
  if (props.initial && props.initial.longitude && props.initial.latitude) {
    selectedPoi.value = {
      name: props.initial.address || '当前定位',
      location: `${props.initial.longitude},${props.initial.latitude}`,
      pname: '', cityname: '', adname: '', address: props.initial.address || ''
    }
    selectedKey.value = '__initial__'
    keyword.value = ''
  } else {
    selectedPoi.value = null
    selectedKey.value = ''
    keyword.value = ''
    pois.value = []
    searched.value = false
  }
}
</script>

<style scoped lang="scss">
.picker-body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.search-bar {
  display: flex;
  gap: 8px;
  align-items: center;
}
.picker-content {
  display: grid;
  grid-template-columns: 280px 1fr;
  gap: 16px;
  height: 360px;
}
.poi-list {
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-sm);
  overflow-y: auto;
  background: var(--agri-cream);
}
.state-tip {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--agri-text-muted);
  font-size: 13px;
}
.poi-item {
  padding: 10px 14px;
  border-bottom: 1px dashed var(--agri-border);
  cursor: pointer;
  transition: background .15s;
  &:hover { background: var(--agri-beige); }
  &.active {
    background: rgba(107, 122, 79, 0.12);
    border-left: 3px solid var(--agri-olive-dk);
    padding-left: 11px;
  }
}
.poi-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--agri-text);
  margin-bottom: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.poi-addr {
  font-size: 12px;
  color: var(--agri-text-muted);
  margin-bottom: 2px;
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.poi-coord {
  font-size: 11px;
  color: var(--agri-stone);
  font-family: monospace;
}
.map-preview {
  position: relative;
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-sm);
  overflow: hidden;
  background: var(--agri-beige);
  display: flex;
  align-items: center;
  justify-content: center;
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}
.map-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: var(--agri-text-muted);
  font-size: 13px;
}
.preview-tag {
  position: absolute;
  bottom: 8px;
  left: 8px;
  display: flex;
  align-items: center;
  gap: 4px;
  background: rgba(255, 252, 245, 0.95);
  padding: 4px 8px;
  border-radius: var(--agri-radius-pill);
  font-size: 12px;
  font-weight: 600;
  color: var(--agri-olive-dk);
  border: 1px solid var(--agri-border);
  max-width: calc(100% - 16px);
  span {
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
}
</style>
