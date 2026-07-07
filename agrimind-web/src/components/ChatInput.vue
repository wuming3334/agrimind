<template>
  <div class="chat-input">
    <div class="input-wrap">
      <button
        v-if="speechSupported"
        class="btn-mic"
        :class="{ 'is-listening': isListening }"
        :title="isListening ? '停止录音' : '点击开始语音输入'"
        :disabled="disabled"
        type="button"
        @click="toggleListen"
      >
        <component :is="isListening ? MicOff : Mic" :size="18" />
        <span v-if="isListening" class="mic-pulse" />
      </button>
      <div class="textarea-wrap">
        <textarea
          ref="taRef"
          v-model="text"
          :placeholder="isListening ? '正在聆听...' : placeholder"
          :disabled="disabled"
          rows="1"
          @keydown.enter.exact.prevent="handleSend"
          @keydown.shift.enter="handleNewline"
          @input="autoResize"
        />
        <span v-if="isListening && interimText" class="interim-hint">{{ interimText }}</span>
      </div>
      <div class="actions">
        <span class="hint">
          <template v-if="isListening">识别中... 再次点击麦克风停止</template>
          <template v-else>Enter 发送 / Shift+Enter 换行</template>
        </span>
        <button v-if="disabled" class="btn-stop" @click="$emit('stop')" type="button">
          <Square :size="14" />
          <span>停止</span>
        </button>
        <button v-else class="btn-send" :disabled="!text.trim()" @click="handleSend" type="button">
          <Send :size="14" />
          <span>发送</span>
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onBeforeUnmount, nextTick } from 'vue'
import { Send, Square, Mic, MicOff } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'

const props = defineProps({
  disabled: { type: Boolean, default: false },
  placeholder: { type: String, default: '问问 AI 农事助手,比如 "番茄叶子发黄怎么办?"' }
})
const emit = defineEmits(['send', 'stop'])

const text = ref('')
const taRef = ref(null)

// === 语音输入相关 ===
const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition
const speechSupported = ref(!!SpeechRecognition)
const isListening = ref(false)
const interimText = ref('')
let recognition = null

if (SpeechRecognition) {
  recognition = new SpeechRecognition()
  recognition.lang = 'zh-CN'
  recognition.continuous = true
  recognition.interimResults = true

  recognition.onresult = (event) => {
    let interim = ''
    let final = ''
    for (let i = event.resultIndex; i < event.results.length; i++) {
      const transcript = event.results[i][0].transcript
      if (event.results[i].isFinal) {
        final += transcript
      } else {
        interim += transcript
      }
    }
    if (final) {
      text.value = (text.value + ' ' + final).trim()
    }
    interimText.value = interim
    nextTick(() => autoResize())
  }

  recognition.onerror = (event) => {
    isListening.value = false
    interimText.value = ''
    if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
      ElMessage.error('请授予麦克风权限后重试')
    } else if (event.error === 'no-speech') {
      ElMessage.warning('未检测到语音,请重试')
    } else {
      ElMessage.error('语音识别出错: ' + event.error)
    }
  }

  recognition.onend = () => {
    isListening.value = false
    interimText.value = ''
  }
}

const toggleListen = () => {
  if (!speechSupported.value) {
    ElMessage.warning('当前浏览器不支持语音输入,请使用 Chrome / Edge')
    return
  }
  if (isListening.value) {
    recognition.stop()
    isListening.value = false
  } else {
    try {
      recognition.start()
      isListening.value = true
    } catch (e) {
      ElMessage.error('启动语音识别失败')
    }
  }
}

onBeforeUnmount(() => {
  if (recognition && isListening.value) {
    recognition.stop()
  }
})

const handleSend = () => {
  const t = text.value.trim()
  if (!t || props.disabled) return
  emit('send', t)
  text.value = ''
  nextTick(() => autoResize())
}

const handleNewline = () => {
  // 默认行为已插入换行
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
.input-wrap {
  display: flex;
  align-items: flex-start;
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
.btn-mic {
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
  &:hover:not(:disabled) {
    background: var(--agri-beige-dk);
  }
  &:disabled {
    opacity: 0.4;
    cursor: not-allowed;
  }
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
