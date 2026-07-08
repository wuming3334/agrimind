<template>
  <div class="chat-input">
    <!-- 附件预览区 -->
    <div v-if="attachments.length" class="attachments">
      <div
        v-for="(att, idx) in attachments"
        :key="idx"
        class="att-item"
      >
        <!-- 图片缩略图 -->
        <div v-if="att.type === 'image'" class="att-image">
          <img :src="att.url" :alt="att.name || '图片'" />
          <button class="att-remove" type="button" @click="removeAttachment(idx)">
            <X :size="12" />
          </button>
        </div>
        <!-- 音频 -->
        <div v-else-if="att.type === 'audio'" class="att-audio">
          <audio :src="att.url" controls preload="metadata" />
          <div class="att-audio-name">
            <FileAudio :size="14" />
            <span>{{ att.name || '音频' }}</span>
          </div>
          <button class="att-remove" type="button" @click="removeAttachment(idx)">
            <X :size="12" />
          </button>
        </div>
      </div>
    </div>

    <div class="input-wrap">
      <button
        v-if="recordingSupported"
        class="btn-tool"
        :class="{ 'is-recording': isRecording }"
        :title="isRecording ? `停止录音 (${recordingTime}s/60s)` : '点击开始录音'"
        :disabled="disabled"
        type="button"
        @click="toggleRecording"
      >
        <component :is="isRecording ? MicOff : Mic" :size="18" />
        <span v-if="isRecording" class="rec-timer">{{ formatDuration(recordingTime) }}</span>
      </button>
      <button
        class="btn-tool"
        :disabled="disabled"
        title="发送图片"
        type="button"
        @click="pickImage"
      >
        <Image :size="18" />
      </button>
      <input
        ref="imageInputRef"
        type="file"
        accept="image/jpeg,image/png,image/gif,image/webp"
        hidden
        multiple
        @change="onImagePicked"
      />
      <div class="textarea-wrap">
        <textarea
          ref="taRef"
          v-model="text"
          :placeholder="placeholderText"
          :disabled="disabled"
          rows="1"
          @keydown.enter.exact.prevent="handleSend"
          @keydown.shift.enter="handleNewline"
          @input="autoResize"
        />
      </div>
      <div class="actions">
        <span class="hint">
          <template v-if="isRecording">录音中... {{ formatDuration(recordingTime) }} / 1:00</template>
          <template v-else>Enter 发送 / Shift+Enter 换行</template>
        </span>
        <button v-if="disabled" class="btn-stop" @click="$emit('stop')" type="button">
          <Square :size="14" />
          <span>停止</span>
        </button>
        <button
          v-else
          class="btn-send"
          :disabled="!canSend"
          @click="handleSend"
          type="button"
        >
          <Send :size="14" />
          <span>发送</span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, nextTick } from 'vue'
import { Send, Square, Mic, MicOff, Image, FileAudio, X } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'
import { uploadImage, uploadAudio } from '@/api/upload'

const props = defineProps({
  disabled: { type: Boolean, default: false },
  placeholder: { type: String, default: '问问 AI 农事助手,比如 "番茄叶子发黄怎么办?"' }
})
const emit = defineEmits(['send', 'stop'])

// === 文本 + 附件 ===
const text = ref('')
const attachments = ref([]) // [{type,url,name}]
const taRef = ref(null)
const imageInputRef = ref(null)

const placeholderText = computed(() => {
  if (isRecording.value) return '正在聆听...'
  return props.placeholder
})

const canSend = computed(() => {
  return text.value.trim().length > 0 || attachments.value.length > 0
})

// === 浏览器录音 ===
const isRecording = ref(false)
const recordingTime = ref(0) // 秒
const recordingSupported = ref(!!(
  typeof window !== 'undefined' &&
  window.MediaRecorder &&
  navigator.mediaDevices?.getUserMedia
))
let mediaRecorder = null
let audioChunks = []
let audioStream = null
let recordingTimer = null
let recordingMaxTimer = null

const formatDuration = (s) => {
  const m = Math.floor(s / 60)
  const sec = s % 60
  return `${m}:${sec.toString().padStart(2, '0')}`
}

const startRecording = async () => {
  try {
    audioStream = await navigator.mediaDevices.getUserMedia({ audio: true })
  } catch (err) {
    if (err.name === 'NotAllowedError' || err.name === 'PermissionDeniedError') {
      ElMessage.error('请授予麦克风权限后重试')
    } else {
      ElMessage.error('无法访问麦克风: ' + (err?.message || '未知错误'))
    }
    return
  }

  const mimeType = MediaRecorder.isTypeSupported('audio/webm;codecs=opus')
    ? 'audio/webm;codecs=opus'
    : MediaRecorder.isTypeSupported('audio/mp4')
      ? 'audio/mp4'
      : 'audio/webm'

  mediaRecorder = new MediaRecorder(audioStream, { mimeType })
  audioChunks = []
  mediaRecorder.ondataavailable = (e) => {
    if (e.data && e.data.size) audioChunks.push(e.data)
  }
  mediaRecorder.onstop = handleRecordingStop
  mediaRecorder.onerror = (e) => {
    ElMessage.error('录音出错: ' + (e?.error?.name || '未知错误'))
    cleanupRecording()
  }

  mediaRecorder.start()
  isRecording.value = true
  recordingTime.value = 0
  recordingTimer = setInterval(() => {
    recordingTime.value += 1
  }, 1000)
  recordingMaxTimer = setTimeout(stopRecording, 60000)
}

const stopRecording = () => {
  if (mediaRecorder && mediaRecorder.state !== 'inactive') {
    mediaRecorder.stop()
  }
  // 清理 UI 状态(计时/超时)在 onstop 回调中执行
}

const handleRecordingStop = async () => {
  const mimeType = mediaRecorder?.mimeType || 'audio/webm'
  const blob = new Blob(audioChunks, { type: mimeType })
  const ext = mimeType.includes('mp4') ? 'm4a' : 'webm'
  const file = new File([blob], `voice-${Date.now()}.${ext}`, { type: mimeType })
  const duration = recordingTime.value

  cleanupRecording()

  try {
    const { data } = await uploadAudio(file)
    attachments.value.push({
      type: 'audio',
      url: data.url,
      name: `语音 ${formatDuration(duration)}`,
      duration,
      mimeType
    })
  } catch (err) {
    ElMessage.error('音频上传失败: ' + (err?.message || '未知错误'))
  }
}

const cleanupRecording = () => {
  isRecording.value = false
  if (recordingTimer) { clearInterval(recordingTimer); recordingTimer = null }
  if (recordingMaxTimer) { clearTimeout(recordingMaxTimer); recordingMaxTimer = null }
  if (audioStream) {
    audioStream.getTracks().forEach(t => t.stop())
    audioStream = null
  }
  mediaRecorder = null
  audioChunks = []
}

const toggleRecording = () => {
  if (!recordingSupported.value) {
    ElMessage.warning('当前浏览器不支持语音录制,请使用 Chrome / Edge / Firefox')
    return
  }
  if (isRecording.value) {
    stopRecording()
  } else {
    startRecording()
  }
}

// === 图片选择 ===
const imageUrlCount = computed(() => attachments.value.filter(a => a.type === 'image').length)

const pickImage = () => imageInputRef.value?.click()
const onImagePicked = async (e) => {
  const files = Array.from(e.target.files || [])
  e.target.value = '' // 重置允许重复选同一文件
  for (const f of files) {
    if (imageUrlCount.value >= 9) {
      ElMessage.warning('最多 9 张图片')
      break
    }
    try {
      const { data } = await uploadImage(f)
      attachments.value.push({ type: 'image', url: data.url, name: f.name })
    } catch (err) {
      ElMessage.error('图片上传失败: ' + (err?.message || '未知错误'))
    }
  }
}

const removeAttachment = (idx) => {
  attachments.value.splice(idx, 1)
}

const handleSend = () => {
  if (!canSend.value || props.disabled) return
  const t = text.value.trim()
  const imageUrls = attachments.value.filter(a => a.type === 'image').map(a => a.url)
  const audioUrls = attachments.value.filter(a => a.type === 'audio').map(a => a.url)
  emit('send', { content: t, imageUrls, audioUrls })
  text.value = ''
  attachments.value = []
  nextTick(() => autoResize())
}

const handleNewline = () => {
  nextTick(() => autoResize())
}

const autoResize = () => {
  const el = taRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 160) + 'px'
}
</script>

<style scoped lang="scss">
.chat-input {
  padding: 16px 24px;
  background: linear-gradient(to top, var(--agri-bg) 60%, transparent);
}
.attachments {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}
.att-item {
  position: relative;
  border-radius: var(--agri-radius-sm);
  overflow: hidden;
}
.att-image {
  width: 72px;
  height: 72px;
  border: 1px solid var(--agri-border);
  background: var(--agri-beige);
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}
.att-audio {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  background: var(--agri-beige);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-sm);
  audio {
    height: 32px;
    max-width: 240px;
  }
}
.att-audio-name {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--agri-text-soft);
  max-width: 160px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.att-remove {
  position: absolute;
  top: 2px;
  right: 2px;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: rgba(58, 46, 31, 0.7);
  color: var(--agri-cream);
  border: none;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  &:hover { background: var(--agri-clay); }
}
.input-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  padding: 12px 16px;
  box-shadow: var(--agri-shadow-sm);
  transition: border-color .2s, box-shadow .2s;
  &:focus-within {
    border-color: var(--agri-olive);
    box-shadow: 0 0 0 3px rgba(107, 122, 79, 0.08);
  }
}
.textarea-wrap {
  flex: 1;
  position: relative;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
textarea {
  width: 100%;
  border: none;
  outline: none;
  resize: none;
  font-family: var(--agri-font-body);
  font-size: 14px;
  line-height: 1.6;
  color: var(--agri-text);
  background: transparent;
  max-height: 160px;
  &::placeholder { color: var(--agri-stone); }
}
.interim-hint {
  font-size: 12px;
  color: var(--agri-text-muted);
  margin-top: 4px;
  font-style: italic;
  min-height: 16px;
}
.actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px dashed var(--agri-border);
  flex: 1 1 100%;
}
.hint {
  font-size: 11px;
  color: var(--agri-stone);
}
.btn-send, .btn-stop {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border-radius: var(--agri-radius-pill);
  border: none;
  font-size: 13px;
  font-weight: 600;
  transition: all .2s;
}
.btn-send {
  background: var(--agri-olive);
  color: var(--agri-cream);
  &:hover:not(:disabled) { background: var(--agri-olive-dk); }
  &:disabled { background: var(--agri-mist); color: var(--agri-stone); cursor: not-allowed; }
}
.btn-stop {
  background: var(--agri-clay);
  color: var(--agri-cream);
  &:hover { background: var(--agri-clay-dk); }
}
.btn-tool {
  position: relative;
  flex: 0 0 36px;
  width: 36px;
  height: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--agri-beige);
  color: var(--agri-olive-dk);
  border: 1px solid var(--agri-border);
  cursor: pointer;
  transition: all .2s;
  flex-shrink: 0;
  &:hover:not(:disabled) { background: var(--agri-beige-dk); }
  &:disabled { opacity: 0.4; cursor: not-allowed; }
  &.is-listening {
    background: var(--agri-clay);
    color: var(--agri-cream);
    border-color: var(--agri-clay);
    animation: mic-pulse-bg 1.2s ease-in-out infinite;
  }
}
.mic-pulse {
  position: absolute;
  top: 0;
  right: 0;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #ff4d4f;
  box-shadow: 0 0 0 0 rgba(255, 77, 79, 0.7);
  animation: mic-pulse-dot 1.2s ease-in-out infinite;
}
@keyframes mic-pulse-bg {
  0%, 100% { box-shadow: 0 0 0 0 rgba(184, 85, 61, 0.4); }
  50%      { box-shadow: 0 0 0 8px rgba(184, 85, 61, 0); }
}
@keyframes mic-pulse-dot {
  0%, 100% { transform: scale(1); }
  50%      { transform: scale(1.4); }
}
</style>
