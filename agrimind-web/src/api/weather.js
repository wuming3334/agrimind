import axios from 'axios'

// 高德 Web 服务 API key (天气作业 web api key)
const AMAP_KEY = '608edbcba208b09473fa44e3e9dc7ca4'
const AMAP_BASE = 'https://restapi.amap.com/v3'

const amap = axios.create({
  baseURL: AMAP_BASE,
  timeout: 10000
})

/**
 * POI 文本搜索(关键字 -> 地点列表)
 * @param {string} keywords 关键字,如 "北京海淀"
 * @param {number} citylimit 是否限制当前城市,默认 false
 * @returns {Promise<Array<{name,address,location,adcode,pname,cityname,adname}>>}
 */
export async function searchPoi(keywords, citylimit = false) {
  if (!keywords || !keywords.trim()) return []
  const { data } = await amap.get('/place/text', {
    params: {
      key: AMAP_KEY,
      keywords: keywords.trim(),
      citylimit: citylimit ? 'true' : 'false',
      offset: 10,
      page: 1,
      extensions: 'base'
    }
  })
  if (data.status !== '1') {
    throw new Error(data.info || '高德 POI 搜索失败')
  }
  return data.pois || []
}

/**
 * 逆地理编码(经纬度 -> adcode / 行政区)
 * @param {number} lng 经度
 * @param {number} lat 纬度
 * @returns {Promise<{adcode, province, city, district, address}>}
 */
export async function regeo(lng, lat) {
  const { data } = await amap.get('/geocode/regeo', {
    params: {
      key: AMAP_KEY,
      location: `${lng},${lat}`,
      extensions: 'base'
    }
  })
  if (data.status !== '1') {
    throw new Error(data.info || '高德逆地理编码失败')
  }
  const comp = data.regeocode?.addressComponent || {}
  return {
    adcode: comp.adcode || '',
    province: Array.isArray(comp.province) ? comp.province[0] : comp.province,
    city: Array.isArray(comp.city) ? comp.city[0] : comp.city,
    district: Array.isArray(comp.district) ? comp.district[0] : comp.district,
    address: data.regeocode?.formatted_address || ''
  }
}

/**
 * 查询天气(实况)
 * @param {string} adcode 城市编码
 * @returns {Promise<{province,city,weather,temperature,winddirection,windpower,humidity,reporttime} | null>}
 */
export async function getWeather(adcode) {
  if (!adcode) return null
  const { data } = await amap.get('/weather/weatherInfo', {
    params: {
      key: AMAP_KEY,
      city: adcode,
      extensions: 'base'
    }
  })
  if (data.status !== '1') {
    throw new Error(data.info || '高德天气查询失败')
  }
  const live = data.lives?.[0]
  if (!live) return null
  return {
    province: live.province,
    city: live.city,
    weather: live.weather,
    temperature: live.temperature,
    winddirection: live.winddirection,
    windpower: live.windpower,
    humidity: live.humidity,
    reporttime: live.reporttime
  }
}

/**
 * 通过经纬度查询天气(自动 regeo + weather)
 * @param {number} lng
 * @param {number} lat
 * @returns {Promise<{adcode, weather, temperature, winddirection, windpower, humidity, reporttime, location} | null>}
 */
export async function getWeatherByLocation(lng, lat) {
  const { adcode, province, city, district, address } = await regeo(lng, lat)
  if (!adcode) return null
  const w = await getWeather(adcode)
  return {
    ...w,
    adcode,
    location: { province, city, district, address }
  }
}
