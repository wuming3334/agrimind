import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/stores/user'

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 30000
})

// 请求拦截器: 注入 Token
service.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers.Authorization = `Bearer ${userStore.token}`
    }
    return config
  },
  (err) => Promise.reject(err)
)

// 响应拦截器: 处理统一响应格式
service.interceptors.response.use(
  (response) => {
    const res = response.data
    // 直接返回 Blob/流 不做处理
    if (response.config.responseType === 'blob' || response.config.responseType === 'stream') {
      return response
    }
    if (res.code === 200) {
      return res
    }
    // 业务错误
    ElMessage.error(res.message || '操作失败')
    return Promise.reject(new Error(res.message || 'Error'))
  },
  (error) => {
    const status = error.response?.status
    const data = error.response?.data
    const msg = data?.message || error.message

    if (status === 401) {
      const userStore = useUserStore()
      userStore.logout()
      ElMessage.error('登录已过期,请重新登录')
      router.push({
        name: 'login',
        query: { redirect: router.currentRoute.value.fullPath }
      })
    } else if (status === 403) {
      ElMessage.error('无权访问')
    } else if (status === 404) {
      ElMessage.error('资源不存在')
    } else {
      ElMessage.error(msg || '网络错误')
    }
    return Promise.reject(error)
  }
)

export default service
