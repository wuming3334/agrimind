<template>
  <div class="weather-widget">
    <!-- 加载中 -->
    <div v-if="loading" class="weather-inner weather--loading">
      <Cloud :size="18" class="weather-ico" />
      <span class="weather-text">天气加载中…</span>
    </div>

    <!-- 无农场定位 -->
    <el-tooltip
      v-else-if="!hasLocation"
      content="请到「农场管理」为农场添加地图定位后查看天气"
      placement="bottom"
    >
      <div class="weather-inner weather--empty">
        <MapPin :size="18" class="weather-ico" />
        <span class="weather-text">农场未定位</span>
      </div>
    </el-tooltip>

    <!-- 查询失败 -->
    <el-tooltip v-else-if="error" :content="error" placement="bottom">
      <div class="weather-inner weather--error">
        <CloudOff :size="18" class="weather-ico" />
        <span class="weather-text">天气暂不可用</span>
      </div>
    </el-tooltip>

    <!-- 正常显示 -->
    <el-tooltip
      v-else
      :content="tipText"
      placement="bottom"
    >
      <div class="weather-inner">
        <component :is="weatherIcon" :size="20" class="weather-ico" />
        <span class="temp">{{ weather.temperature }}°</span>
        <span class="sep">·</span>
        <span class="weather-text">{{ weather.weather }}</span>
        <span class="sep" v-if="jieQi">·</span>
        <span class="jie-qi" v-if="jieQi">{{ jieQi }}</span>
        <span class="sep">·</span>
        <span class="wind">{{ windText }}</span>
      </div>
    </el-tooltip>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import {
  Sun, Cloud, CloudSun, CloudRain, CloudDrizzle,
  CloudSnow, CloudLightning, CloudFog, CloudOff, MapPin, Wind
} from 'lucide-vue-next'
import { getWeatherByLocation } from '@/api/weather'
import { Lunar } from 'lunar-javascript'

const props = defineProps({
  // 当前选中农场对象, 需包含 longitude / latitude
  farm: { type: Object, default: null }
})

const loading = ref(false)
const error = ref('')
const weather = ref(null)
const locationName = ref('')

const hasLocation = computed(() => {
  const lng = props.farm?.longitude
  const lat = props.farm?.latitude
  return lng != null && lat != null && lng !== '' && lat !== ''
})

// 计算当前节气(取最近一个已过的节气)
const jieQi = computed(() => {
  try {
    const lunar = Lunar.fromDate(new Date())
    const table = lunar.getJieQiTable() || {}
    const today = new Date()
    today.setHours(0, 0, 0, 0)
    // 仅保留中文名节气(过滤 DA_XUE 等英文别名)
    const cnNames = ['冬至','小寒','大寒','立春','雨水','惊蛰','春分','清明','谷雨','立夏','小满','芒种','夏至','小暑','大暑','立秋','处暑','白露','秋分','寒露','霜降','立冬','小雪','大雪']
    const entries = cnNames
      .map(name => {
        const v = table[name]
        if (!v) return null
        const d = new Date(v.toString())
        d.setHours(0, 0, 0, 0)
        return { name, date: d }
      })
      .filter(x => x && x.date <= today)
      .sort((a, b) => b.date - a.date)
    return entries.length ? entries[0].name : ''
  } catch (e) {
    return ''
  }
})

// 天气图标
const weatherIcon = computed(() => {
  const w = weather.value?.weather || ''
  if (w.includes('雷')) return CloudLightning
  if (w.includes('大雨') || w.includes('暴雨')) return CloudRain
  if (w.includes('雨')) return CloudDrizzle
  if (w.includes('雪') || w.includes('冰雹')) return CloudSnow
  if (w.includes('雾') || w.includes('霾')) return CloudFog
  if (w.includes('晴')) return Sun
  if (w.includes('云') || w.includes('阴')) return CloudSun
  return Cloud
})

const windText = computed(() => {
  if (!weather.value) return ''
  const dir = weather.value.winddirection || ''
  const power = weather.value.windpower || ''
  if (!dir && !power) return ''
  if (dir && power) return `${dir}风${power}级`
  return dir || `风力${power}级`
})

const tipText = computed(() => {
  if (!weather.value) return ''
  const loc = locationName.value || ''
  const t = weather.value.reporttime || ''
  return `${loc} · 数据更新于 ${t}`
})

// 缓存 key: 按农场 ID + 经纬度维度(改定位后 key 变化,避免命中旧缓存)
const cacheKey = (farm) => {
  const lng = farm?.longitude != null ? Number(farm.longitude).toFixed(4) : 'null'
  const lat = farm?.latitude != null ? Number(farm.latitude).toFixed(4) : 'null'
  return `agrimind:weather:${farm?.id || 'default'}:${lng},${lat}`
}

async function fetchWeather() {
  if (!hasLocation.value) {
    weather.value = null
    return
  }
  const farm = props.farm
  // 读缓存(30 分钟内有效)
  const cacheKeyL = cacheKey(farm)
  try {
    const raw = localStorage.getItem(cacheKeyL)
    if (raw) {
      const cache = JSON.parse(raw)
      const age = Date.now() - cache.ts
      if (age < 30 * 60 * 1000) {
        weather.value = cache.weather
        locationName.value = cache.locationName
        return
      }
    }
  } catch (e) { /* ignore */ }

  loading.value = true
  error.value = ''
  try {
    const res = await getWeatherByLocation(
      Number(farm.longitude),
      Number(farm.latitude)
    )
    if (!res) {
      weather.value = null
      error.value = '未获取到天气数据'
    } else {
      weather.value = res
      const loc = res.location
      locationName.value = loc
        ? `${loc.province || ''}${loc.city === loc.province ? '' : loc.city || ''}${loc.district || ''}`
        : ''
      // 写缓存
      try {
        localStorage.setItem(cacheKeyL, JSON.stringify({
          ts: Date.now(),
          weather: res,
          locationName: locationName.value
        }))
      } catch (e) { /* ignore */ }
    }
  } catch (e) {
    error.value = e.message || '天气查询失败'
    weather.value = null
  } finally {
    loading.value = false
  }
}

watch(() => props.farm?.id, () => fetchWeather())
watch(() => [props.farm?.longitude, props.farm?.latitude], () => fetchWeather())
onMounted(() => fetchWeather())

defineExpose({ refresh: fetchWeather })
</script>

<style scoped lang="scss">
.weather-widget {
  display: inline-flex;
  align-items: center;
}
.weather-inner {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 14px;
  border-radius: var(--agri-radius-pill);
  background: linear-gradient(135deg, rgba(159, 197, 232, 0.18), rgba(107, 122, 79, 0.10));
  border: 1px solid rgba(107, 122, 79, 0.18);
  color: var(--agri-text);
  font-size: 13px;
  white-space: nowrap;
  transition: all .2s;
}
.weather-ico {
  color: var(--agri-olive-dk);
  flex-shrink: 0;
}
.temp {
  font-family: var(--agri-font-display);
  font-size: 18px;
  font-weight: 700;
  color: var(--agri-olive-dk);
  line-height: 1;
  letter-spacing: -0.02em;
}
.sep {
  color: var(--agri-text-muted);
  opacity: .5;
}
.weather-text {
  font-weight: 500;
}
.jie-qi {
  color: var(--agri-olive);
  font-weight: 600;
}
.wind {
  color: var(--agri-text-muted);
  font-size: 12px;
}
.weather--loading,
.weather--empty,
.weather--error {
  background: var(--agri-beige);
  border-color: var(--agri-border);
  color: var(--agri-text-muted);
  .weather-ico { color: var(--agri-text-muted); }
}
</style>
