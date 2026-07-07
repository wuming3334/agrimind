import request from './request'

export const listSessions = () => request.get('/chat/sessions')
export const createSession = (title) =>
  request.post('/chat/sessions', { title: title || '' })
export const getSession = (id) => request.get(`/chat/sessions/${id}`)
export const deleteSession = (id) => request.delete(`/chat/sessions/${id}`)

/**
 * 流式发送消息(支持多模态: 文本 + 图片 + 音频)
 *
 * 后端返回 SSE, 每个事件形如:
 *   event: start
 *   data: {"sessionId":1}
 *   (空行)
 *   event: delta
 *   data: {"delta":"..."}
 *   event: done
 *   data: {"length":123}
 *   event: error
 *   data: {"error":"..."}
 *   event: ping       (心跳, 可选)
 *   data: {"ts":...}
 *
 * @param sessionId 会话ID
 * @param payload { content, imageUrls, audioUrls }
 * @param signal AbortSignal
 * @param handlers { onStart, onDelta, onDone, onError }
 */
export const sendMessageStream = async (sessionId, payload, signal, handlers = {}) => {
  const { content, imageUrls, audioUrls } = payload || {}
  const { onStart, onDelta, onDone, onError } = handlers
  const token = localStorage.getItem('agrimind_token') || ''
  let started = false
  try {
    const resp = await fetch(
      `${import.meta.env.VITE_API_BASE || '/api'}/chat/sessions/${sessionId}/messages`,
      {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`,
          'Accept': 'text/event-stream'
        },
        body: JSON.stringify({
          content: content || '',
          imageUrls: imageUrls || [],
          audioUrls: audioUrls || []
        }),
        signal
      }
    )

    if (!resp.ok) {
      const text = await resp.text().catch(() => '')
      throw new Error(text || `HTTP ${resp.status}`)
    }

    const reader = resp.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      // 按 SSE 协议拆分(空行分隔事件)
      const parts = buffer.split(/\n\n/)
      buffer = parts.pop() || ''
      for (const part of parts) {
        // 解析 event: 与 data: 字段
        let eventName = 'message'
        const dataLines = []
        for (const line of part.split('\n')) {
          if (line.startsWith('event:')) {
            eventName = line.slice(6).trim()
          } else if (line.startsWith('data:')) {
            dataLines.push(line.slice(5).trim())
          } else if (line.startsWith(':')) {
            // 注释行, 忽略
          }
        }
        if (dataLines.length === 0) continue
        const dataPayload = dataLines.join('\n')

        if (eventName === 'ping') continue // 心跳无需处理
        if (eventName === 'start') {
          if (!started) {
            started = true
            onStart?.()
          }
          continue
        }
        if (eventName === 'done') {
          onDone?.()
          return
        }
        if (eventName === 'error') {
          let msg = dataPayload
          try {
            const obj = JSON.parse(dataPayload)
            if (obj.error) msg = obj.error
          } catch (e) { /* 保留原文 */ }
          onError?.(new Error(msg))
          return
        }
        // 兜底: 'message' 或 'delta'
        try {
          const obj = JSON.parse(dataPayload)
          if (obj.delta !== undefined) {
            if (!started) {
              started = true
              onStart?.()
            }
            onDelta?.(obj.delta)
          } else if (obj.error) {
            onError?.(new Error(obj.error))
            return
          }
        } catch (e) {
          // 非 JSON 跳过
        }
      }
    }
    // 流正常结束但未收到 done 事件(兼容老版本后端)
    if (!started) onStart?.()
    onDone?.()
  } catch (err) {
    if (err.name === 'AbortError') return
    onError?.(err)
  }
}
