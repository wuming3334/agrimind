import { defineStore } from 'pinia'
import {
  listSessions,
  createSession,
  getSession,
  deleteSession,
  sendMessageStream
} from '@/api/chat'

/**
 * 从后端 attachments JSON 字符串中按 type 拆出 URL 列表
 */
function parseAttachments(json, type) {
  if (!json) return []
  try {
    const arr = JSON.parse(json)
    if (!Array.isArray(arr)) return []
    return arr.filter(a => a && a.type === type).map(a => a.url).filter(Boolean)
  } catch (e) {
    return []
  }
}

export const useChatStore = defineStore('chat', {
  state: () => ({
    sessions: [],
    activeSessionId: null,
    messages: [],
    isStreaming: false,
    abortController: null
  }),

  getters: {
    activeSession: (state) =>
      state.sessions.find(s => s.id === state.activeSessionId) || null
  },

  actions: {
    async fetchSessions() {
      const { data } = await listSessions()
      this.sessions = data
    },

    async createNew(title) {
      const { data } = await createSession(title)
      this.sessions.unshift(data)
      this.activeSessionId = data.id
      this.messages = []
      return data
    },

    async selectSession(id) {
      this.activeSessionId = id
      const { data } = await getSession(id)
      // 解析 attachments JSON 拆出 imageUrls/audioUrls
      this.messages = (data.messages || []).map(m => ({
        ...m,
        imageUrls: parseAttachments(m.attachments, 'image'),
        audioUrls: parseAttachments(m.attachments, 'audio')
      }))
    },

    async removeSession(id) {
      await deleteSession(id)
      this.sessions = this.sessions.filter(s => s.id !== id)
      if (this.activeSessionId === id) {
        this.activeSessionId = null
        this.messages = []
      }
    },

    /**
     * 发送消息并接收流式回复(支持多模态)
     * @param payload { content, imageUrls, audioUrls }
     */
    async sendMessage(payload) {
      const content = payload?.content || ''
      const imageUrls = payload?.imageUrls || []
      const audioUrls = payload?.audioUrls || []

      // 用户消息(含附件)
      this.messages.push({
        role: 'user',
        content,
        imageUrls: [...imageUrls],
        audioUrls: [...audioUrls],
        createTime: new Date().toISOString()
      })
      // 占位 AI 消息
      const aiMsg = {
        role: 'assistant',
        content: '',
        streaming: true,
        // pending: 等待首个 token; streaming: 正在流式接收
        phase: 'pending',
        createTime: new Date().toISOString()
      }
      this.messages.push(aiMsg)
      // 关键: 捕获该消息在数组中的索引, 后续必须通过 store.messages[idx] 更新
      // 这样才能走 Vue 的 reactive proxy set 陷阱, 触发组件重渲染。
      // 直接修改 aiMsg.xxx 是修改原始 plain object, 不会触发响应式, 也不会更新 DOM。
      const msgIndex = this.messages.length - 1
      const updateMsg = (patch) => {
        // 通过数组索引访问, 经过 reactive proxy 拦截, 触发响应式更新
        this.messages[msgIndex] = { ...this.messages[msgIndex], ...patch }
      }
      this.isStreaming = true

      // 取消上一次请求
      if (this.abortController) this.abortController.abort()
      this.abortController = new AbortController()

      try {
        await sendMessageStream(
          this.activeSessionId,
          { content, imageUrls, audioUrls },
          this.abortController.signal,
          {
            // onStart: 后端确认连接已建立, 切换为"正在生成"状态
            onStart: () => updateMsg({ phase: 'streaming' }),
            // onDelta: 增量追加
            onDelta: (delta) => {
              const cur = this.messages[msgIndex]
              if (cur) updateMsg({ content: (cur.content || '') + delta })
            },
            // onDone: 流式结束
            onDone: () => {
              updateMsg({ streaming: false, phase: 'done' })
              this.isStreaming = false
            },
            // onError: 异常
            onError: (err) => {
              if (err && err.name === 'AbortError') return
              const cur = this.messages[msgIndex]
              const prev = cur?.content || ''
              updateMsg({
                content: prev + `\n\n> ⚠ AI 服务异常: ${err?.message || '未知错误'}`,
                streaming: false,
                phase: 'error'
              })
              this.isStreaming = false
            }
          }
        )
        // 刷新会话列表(标题可能更新)
        this.fetchSessions()
      } catch (e) {
        if (e.name !== 'AbortError') {
          const cur = this.messages[msgIndex]
          const prev = cur?.content || ''
          updateMsg({ content: prev + `\n\n> ⚠ 请求失败: ${e.message}` })
        }
        updateMsg({
          streaming: false,
          phase: e.name === 'AbortError' ? 'aborted' : 'error'
        })
        this.isStreaming = false
      }
    },

    stopStreaming() {
      if (this.abortController) {
        this.abortController.abort()
        this.isStreaming = false
      }
    }
  }
})
