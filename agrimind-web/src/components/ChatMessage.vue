<template>
  <div class="chat-message" :class="`chat-message--${role}`">
    <div class="avatar">
      <img v-if="avatarUrl" :src="avatarUrl" alt="">
      <component v-else :is="avatarIcon" :size="18" />
    </div>
    <div class="body">
      <div class="meta">
        <span class="name">{{ role === 'user' ? '我' : 'AI农业助手' }}</span>
        <button
          v-if="role === 'assistant' && ttsSupported && content"
          class="tts-btn"
          :class="{ 'is-playing': isSpeaking }"
          :title="isSpeaking ? '停止朗读' : '朗读'"
          type="button"
          @click="toggleSpeak"
        >
          <component :is="isSpeaking ? Square : Volume2" :size="13" />
        </button>
      </div>
      <!-- 用户消息的附件(图/音频)放在内容上方 -->
      <div v-if="role === 'user' && (imageUrls.length || audioUrls.length)" class="attachments">
        <img
          v-for="(u, i) in imageUrls"
          :key="'img-' + i"
          :src="u"
          class="att-img"
          referrerpolicy="no-referrer"
          alt="附件图片"
          @click="openPreview(u)"
        />
        <div v-for="(u, i) in audioUrls" :key="'aud-' + i" class="att-aud">
          <audio :src="u" controls preload="metadata" />
        </div>
      </div>
      <!-- 等待首个 token: 显示打字气泡 -->
      <div
        v-if="phase === 'pending'"
        class="content content--typing"
      >
        <span class="typing-dot"></span>
        <span class="typing-dot"></span>
        <span class="typing-dot"></span>
        <span class="typing-hint">正在思考…</span>
      </div>
      <!-- 正在流式接收 / 已完成 / 出错: 显示内容(带光标) -->
      <div
        v-else-if="content"
        class="content"
        :class="{ 'agri-cursor': streaming }"
        v-html="rendered"
      ></div>
    </div>

    <!-- 图片预览(简单灯箱) -->
    <el-image-viewer
      v-if="previewUrl"
      :url-list="[previewUrl]"
      @close="previewUrl = ''"
    />
  </div>
</template>

<script setup>
import { ref, computed, onUnmounted, watch } from 'vue'
import MarkdownIt from 'markdown-it'
import { Sprout, User, Volume2, Square } from 'lucide-vue-next'
import { ElImageViewer } from 'element-plus'

const props = defineProps({
  role: { type: String, required: true },
  content: { type: String, default: '' },
  time: { type: String, default: '' },
  streaming: { type: Boolean, default: false },
  phase: { type: String, default: 'done' },
  userAvatar: { type: String, default: '' },
  imageUrls: { type: Array, default: () => [] },
  audioUrls: { type: Array, default: () => [] }
})

const md = new MarkdownIt({
  html: false, linkify: true, breaks: true, typographer: true
})
const rendered = computed(() => props.content ? md.render(props.content) : '')
const avatarUrl = computed(() => props.role === 'user' ? props.userAvatar : '')
const avatarIcon = computed(() => props.role === 'user' ? User : Sprout)
const previewUrl = ref('')
const openPreview = (u) => { previewUrl.value = u }

// ============ TTS 语音朗读 ============
const ttsSupported = typeof window !== 'undefined' && 'speechSynthesis' in window
const isSpeaking = ref(false)

// 等待 voices 异步加载完成 (Chrome 加载时机不确定)
function getVoices() {
  return new Promise((resolve) => {
    if (!ttsSupported) return resolve([])
    let voices = window.speechSynthesis.getVoices()
    if (voices && voices.length) return resolve(voices)
    const handler = () => {
      const v = window.speechSynthesis.getVoices()
      if (v && v.length) {
        window.speechSynthesis.onvoiceschanged = null
        resolve(v)
      }
    }
    window.speechSynthesis.onvoiceschanged = handler
    // 兜底: 1.5s 后强制返回
    setTimeout(() => {
      window.speechSynthesis.onvoiceschanged = null
      resolve(window.speechSynthesis.getVoices() || [])
    }, 1500)
  })
}

// 选取最佳中文 voice (zh-CN > zh-Hans > zh > 第一个可用)
async function pickChineseVoice() {
  const voices = await getVoices()
  if (!voices.length) return null
  return (
    voices.find(v => /zh[-_]CN/i.test(v.lang)) ||
    voices.find(v => /^zh/i.test(v.lang)) ||
    voices[0]
  )
}

// 缓存 voices 加载 promise, 避免每次朗读都重新等待
let ttsReady = null
let currentVoice = null  // 当前正在使用的 voice, 供流式增量用

// 句子队列: 已识别完整(以 。!? 结尾)的句子排队播放
let queue = []
let currentUtter = null
let lastSpokenIndex = 0  // 上次朗读到 content 的字符位置
let fullTextBuffer = ''  // 累计已接收 content(供增量切句)

const TTS_LIMIT = 2000  // 单次朗读字符上限

function splitSentences(text) {
  // 简单中文/英文混合句号切分
  return text.split(/(?<=[。!?！？\n])/g).filter(s => s.trim())
}

function makeUtter(text) {
  const u = new SpeechSynthesisUtterance(text)
  if (currentVoice) {
    u.voice = currentVoice
    u.lang = currentVoice.lang
  } else {
    u.lang = 'zh-CN'
  }
  u.rate = 1.0
  u.pitch = 1.0
  u.onend = () => {
    currentUtter = null
    playNext()
  }
  u.onerror = (e) => {
    // 过滤 cancel / interrupt 噪音, 避免误清空队列
    if (e.error !== 'interrupted' && e.error !== 'canceled') {
      console.warn('[TTS] 播放出错:', e.error, text?.slice(0, 30))
    }
    currentUtter = null
    playNext()
  }
  return u
}

// 解决 Chrome speechSynthesis 队列卡顿: cancel 后 setTimeout + resume
function speakUtter(u) {
  try { window.speechSynthesis.cancel() } catch (e) { /* noop */ }
  setTimeout(() => {
    try {
      if (window.speechSynthesis.paused) {
        window.speechSynthesis.resume()
      }
      window.speechSynthesis.speak(u)
    } catch (e) {
      console.error('[TTS] speak 失败:', e)
      isSpeaking.value = false
    }
  }, 60)
}

function playNext() {
  if (queue.length === 0) {
    isSpeaking.value = false
    return
  }
  const item = queue.shift()
  // item 可能是字符串(初始 splitSentences 队列) 或 SpeechSynthesisUtterance(流式增量)
  currentUtter = typeof item === 'string' ? makeUtter(item) : item
  speakUtter(currentUtter)
}

const toggleSpeak = () => {
  if (!ttsSupported) return
  if (isSpeaking.value) {
    stopSpeak()
  } else {
    startSpeak()
  }
}

const startSpeak = async () => {
  stopSpeak()
  if (!props.content || !props.content.trim()) return

  // 等待 voices 加载 (首次), 缓存 promise
  ttsReady = ttsReady || pickChineseVoice()
  currentVoice = await ttsReady
  if (!currentVoice) {
    console.warn('[TTS] 系统未找到可用的语音, 请在系统设置安装中文 TTS 引擎')
  }

  let text = props.content
  // 去掉 markdown 标记
  text = text.replace(/[#*_`>\-]+/g, '').replace(/!\[.*?\]\(.*?\)/g, '').replace(/\[(.*?)\]\(.*?\)/g, '$1')
  if (text.length > TTS_LIMIT) text = text.slice(0, TTS_LIMIT) + '…(内容已截断)'

  queue = splitSentences(text)
  if (queue.length === 0) {
    console.warn('[TTS] 朗读内容为空')
    isSpeaking.value = false
    return
  }
  isSpeaking.value = true
  lastSpokenIndex = props.content.length
  fullTextBuffer = ''
  playNext()
}

const stopSpeak = () => {
  try { window.speechSynthesis.cancel() } catch (e) { /* noop */ }
  queue = []
  currentUtter = null
  isSpeaking.value = false
  lastSpokenIndex = 0
  fullTextBuffer = ''
}

// 监听 streaming: 流式时把新增的"完整句"加入队列
watch(() => props.content, (newContent) => {
  if (!isSpeaking.value || !props.streaming) return
  if (!newContent || newContent.length <= lastSpokenIndex) return
  const delta = newContent.slice(lastSpokenIndex)
  lastSpokenIndex = newContent.length
  // 累计到 fullTextBuffer, 按句号切出完整句入队
  fullTextBuffer += delta
  const parts = fullTextBuffer.split(/(?<=[。!?！？\n])/g)
  if (parts.length > 1) {
    const complete = parts.slice(0, -1).map(s => s.trim()).filter(Boolean)
    fullTextBuffer = parts[parts.length - 1]
    for (const s of complete) {
      if (queue.length < 50) queue.push(makeUtter(s))  // 防爆队列
    }
  }
})

// 卸载或切换时停止朗读
onUnmounted(() => stopSpeak())
</script>

<style scoped lang="scss">
.chat-message {
  display: flex;
  gap: 12px;
  padding: 16px 24px;
  animation: agri-fade-in .3s ease-out both;

  &--user {
    flex-direction: row-reverse;
    .body { align-items: flex-end; }
    .content {
      background: var(--agri-olive);
      color: var(--agri-cream);
      border-radius: 16px 4px 16px 16px;
    }
    .meta { flex-direction: row-reverse; }
  }
  &--assistant {
    .content {
      background: var(--agri-cream);
      color: var(--agri-text);
      border: 1px solid var(--agri-border);
      border-radius: 4px 16px 16px 16px;
    }
  }
}
.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--agri-olive);
  color: var(--agri-cream);
  overflow: hidden;
  img { width: 100%; height: 100%; object-fit: cover; }
}
.chat-message--assistant .avatar {
  background: var(--agri-clay);
}
.body {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-width: 70%;
}
.meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 11px;
  color: var(--agri-text-muted);
}
.name { font-weight: 600; color: var(--agri-text-soft); }
.attachments {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 4px;
  max-width: 360px;
}
.att-img {
  width: 96px;
  height: 96px;
  object-fit: cover;
  border-radius: 8px;
  border: 1px solid var(--agri-border);
  cursor: zoom-in;
  transition: transform .2s;
  &:hover { transform: scale(1.04); }
}
.att-aud audio {
  height: 36px;
  max-width: 280px;
}
.content {
  padding: 10px 14px;
  font-size: 14px;
  line-height: 1.65;
  word-wrap: break-word;
  :deep(p) { margin: 0 0 8px; &:last-child { margin: 0; } }
  :deep(ul), :deep(ol) { padding-left: 18px; margin: 4px 0 8px; }
  :deep(li) { margin: 2px 0; }
  :deep(code) {
    background: rgba(184, 85, 61, 0.1);
    padding: 1px 6px;
    border-radius: 4px;
    font-family: 'DM Sans', monospace;
    font-size: 13px;
    color: var(--agri-clay);
  }
  :deep(pre) {
    background: rgba(58, 46, 31, 0.05);
    padding: 10px 12px;
    border-radius: 6px;
    overflow-x: auto;
    margin: 8px 0;
    code {
      background: transparent;
      padding: 0;
      color: var(--agri-text);
    }
  }
  :deep(table) {
    border-collapse: collapse;
    width: 100%;
    margin: 8px 0;
    th, td {
      border: 1px solid var(--agri-border);
      padding: 6px 10px;
      text-align: left;
      font-size: 13px;
    }
    th { background: var(--agri-beige); }
  }
  :deep(blockquote) {
    border-left: 3px solid var(--agri-clay);
    padding-left: 12px;
    color: var(--agri-text-muted);
    margin: 8px 0;
  }
  :deep(img) {
    max-width: 100%;
    border-radius: 6px;
    margin: 4px 0;
  }
}

/* 等待首个 token 的"打字气泡" */
.content--typing {
  display: flex;
  align-items: center;
  gap: 6px;
  min-height: 38px;
}
.typing-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--agri-clay);
  display: inline-block;
  animation: agri-typing 1.2s infinite ease-in-out;
  &:nth-child(2) { animation-delay: .15s; }
  &:nth-child(3) { animation-delay: .3s; }
}
.typing-hint {
  margin-left: 4px;
  color: var(--agri-text-muted);
  font-size: 12px;
}
@keyframes agri-typing {
  0%, 60%, 100% { transform: translateY(0); opacity: .4; }
  30% { transform: translateY(-4px); opacity: 1; }
}

/* TTS 朗读按钮 */
.tts-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border: 1px solid var(--agri-border);
  background: var(--agri-cream);
  color: var(--agri-text-muted);
  border-radius: 6px;
  cursor: pointer;
  padding: 0;
  margin-left: 4px;
  transition: all .2s;
  &:hover {
    color: var(--agri-olive);
    border-color: var(--agri-olive);
  }
  &.is-playing {
    color: var(--agri-cream);
    background: var(--agri-olive);
    border-color: var(--agri-olive);
    animation: agri-pulse 1.4s ease-in-out infinite;
  }
}
@keyframes agri-pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(107, 122, 79, 0.4); }
  50% { box-shadow: 0 0 0 4px rgba(107, 122, 79, 0); }
}
</style>
