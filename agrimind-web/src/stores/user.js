import { defineStore } from 'pinia'
import { login as apiLogin, register as apiRegister, getMe, updateMe } from '@/api/auth'

const TOKEN_KEY = 'agrimind_token'
const USER_KEY = 'agrimind_user'

/**
 * 解析 JWT payload, 失败返回 null
 * JWT 格式: header.payload.signature, 仅取 payload 段做 base64url 解码
 */
function decodeJwtPayload(token) {
  if (!token || typeof token !== 'string') return null
  const parts = token.split('.')
  if (parts.length !== 3) return null
  try {
    // base64url -> base64
    let payload = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    // 补齐 padding
    const pad = payload.length % 4
    if (pad) payload += '='.repeat(4 - pad)
    const json = decodeURIComponent(
      atob(payload)
        .split('')
        .map(c => '%' + c.charCodeAt(0).toString(16).padStart(2, '0'))
        .join('')
    )
    return JSON.parse(json)
  } catch (e) {
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  }),

  getters: {
    isLoggedIn: (state) => !!state.token,
    /** token 是否已过期(基于 JWT exp 字段判断) */
    isTokenExpired: (state) => {
      if (!state.token) return true
      const payload = decodeJwtPayload(state.token)
      if (!payload || !payload.exp) return true
      // exp 是秒级时间戳, 留 30s 缓冲避免边界请求失败
      return Date.now() / 1000 > payload.exp - 30
    },
    username: (state) => state.user?.username || '',
    nickname: (state) => state.user?.nickname || state.user?.username || '',
    avatar: (state) => state.user?.avatar || '',
    role: (state) => state.user?.role || 'user',
    isSuperAdmin: (state) => state.user?.role === 'super_admin',
    isAdmin: (state) => state.user?.role === 'admin' || state.user?.role === 'super_admin'
  },

  actions: {
    async login(payload) {
      const { data } = await apiLogin(payload)
      this.token = data.token
      this.user = data.user
      localStorage.setItem(TOKEN_KEY, this.token)
      localStorage.setItem(USER_KEY, JSON.stringify(this.user))
      return data
    },

    async register(payload) {
      return apiRegister(payload)
    },

    async fetchMe() {
      const { data } = await getMe()
      this.user = data
      localStorage.setItem(USER_KEY, JSON.stringify(this.user))
      return data
    },

    async updateProfile(payload) {
      const { data } = await updateMe(payload)
      this.user = data
      localStorage.setItem(USER_KEY, JSON.stringify(this.user))
      return data
    },

    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }
})
