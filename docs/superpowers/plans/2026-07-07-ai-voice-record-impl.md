# AI 语音消息(浏览器内录音)实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 升级 AgriMind AI 聊天输入框的 Mic 按钮,从"Web Speech API 实时语音转文字"改为"浏览器内录音 + 自动上传 + 发送音频附件",实现类微信语音消息体验。

**Architecture:** 完全前端改动。`ChatInput.vue` 中:删除 Web Speech API 与 FileAudio 文件选择逻辑,新增 MediaRecorder 录音服务;点按 Mic 切换录音/停止,60 秒自动停止,录音结束后自动调用现有 `uploadAudio` 接口上传,生成的音频 URL 走现有 `chat_message.attachments` JSON 通道被多模态模型识别。后端零改动。

**Tech Stack:** Vue 3 + Vite, Element Plus, lucide-vue-next, MediaRecorder API, getUserMedia API, 通义千问 DashScope Omni (`qwen3.5-omni-flash`,沿用 `2026-07-07-ai-multimodal-chat` 接入)

---

## File Structure

### 前端
- `agrimind-web/src/components/ChatInput.vue` — 大改(删除 Web Speech + FileAudio;新增 MediaRecorder 录音;扩展 attachment 结构)
- `agrimind-web/src/components/ChatMessage.vue` — 不改(沿用现有 audio 渲染,语音消息自动复用)

### 后端
- 无改动

### 文档
- `docs/superpowers/specs/2026-07-07-ai-voice-record-design.md` — 已写(设计 spec)

---

### Task 1: 删除 ChatInput.vue 中 Web Speech API 与 FileAudio 相关代码

**Files:**
- Modify: `agrimind-web/src/components/ChatInput.vue:115-272`(script setup 部分)
- Modify: `agrimind-web/src/components/ChatInput.vue:31-77`(template 工具栏与 file inputs)

- [ ] **Step 1: 删除 Web Speech API 相关 script 代码**

在 `agrimind-web/src/components/ChatInput.vue` 中删除以下内容(从 `// === 语音输入(沿用) ===` 开始到 `onBeforeUnmount(() => { if (recognition && isListening.value) recognition.stop() })` 整段约 60 行):

```js
// === 语音输入(沿用) ===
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
      if (event.results[i].isFinal) final += transcript
      else interim += transcript
    }
    if (final) text.value = (text.value + ' ' + final).trim()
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
  if (recognition && isListening.value) recognition.stop()
})
```

- [ ] **Step 2: 删除 FileAudio 按钮(模板第 53-61 行)**

删除以下模板片段:

```vue
<button
  class="btn-tool"
  :disabled="disabled"
  title="发送音频"
  type="button"
  @click="pickAudio"
>
  <FileAudio :size="18" />
</button>
```

- [ ] **Step 3: 删除 audio input 与音频选择 script 代码**

删除模板中的 audio file input(第 70-77 行):

```vue
<input
  ref="audioInputRef"
  type="file"
  accept="audio/mp3,audio/wav,audio/m4a,audio/webm,audio/ogg,audio/amr,audio/mpeg"
  hidden
  multiple
  @change="onAudioPicked"
/>
```

删除 script 中的 audioInputRef 声明:

```js
const audioInputRef = ref(null)
```

删除 `audioUrlCount` 计算属性(因为不再需要 3 段音频限制):

```js
const audioUrlCount = computed(() => attachments.value.filter(a => a.type === 'audio').length)
```

删除音频选择函数:

```js
// === 音频选择 ===
const pickAudio = () => audioInputRef.value?.click()
const onAudioPicked = async (e) => {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  for (const f of files) {
    if (audioUrlCount.value >= 3) {
      ElMessage.warning('最多 3 段音频')
      break
    }
    try {
      const { data } = await uploadAudio(f)
      attachments.value.push({ type: 'audio', url: data.url, name: f.name })
    } catch (err) {
      ElMessage.error('音频上传失败: ' + (err?.message || '未知错误'))
    }
  }
}
```

- [ ] **Step 4: 删除 import 声明**

`agrimind-web/src/components/ChatInput.vue` 第 117 行附近,简化 import:

```js
import { Send, Square, Mic, MicOff, Image, X } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'
import { uploadImage, uploadAudio } from '@/api/upload'
```

(从 lucide-vue-next 移除 `FileAudio`,`uploadAudio` 仍保留供录音上传使用。)

- [ ] **Step 5: 删除 template 中不再使用的元素**

删除 Mic 按钮上的 `:class="{ 'is-listening': isListening }"`、动态 title、interim-hint 元素、placeholderText 计算属性中的 `isListening` 分支、`.actions` 中 `template v-if="isListening"` 提示。Mic 按钮保留 `<button v-if="speechSupported" ...>` 整体结构(下个 Task 改造),先保留 `speechSupported` 引用占位以便删除编译时无未使用警告。

注:本 Task 不删除 `speechSupported` 引用,留到 Task 2 替换为 `recordingSupported`。

- [ ] **Step 6: 编译验证**

Run: `cd agrimind-web && npm run build`
Expected: 编译成功(可能仍有 `speechSupported` 未使用警告,可忽略;Task 2 会清理)

- [ ] **Step 7: 提交**

```bash
git add agrimind-web/src/components/ChatInput.vue
git commit -m "refactor(chat): 移除 Web Speech API 与音频文件选择,准备接入 MediaRecorder"
```

---

### Task 2: 接入 MediaRecorder 录音核心逻辑

**Files:**
- Modify: `agrimind-web/src/components/ChatInput.vue`(script setup 部分,在删除旧代码后新增录音服务)

- [ ] **Step 1: 新增录音状态与引用**

在 `agrimind-web/src/components/ChatInput.vue` 的 `<script setup>` 中,删除 `const text = ref('')` 附近的 `// === 文本 + 附件 ===` 段落后,新增以下内容(放在 import 之后、`text`/`attachments` 声明之前):

```js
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
```

- [ ] **Step 2: 新增录音函数**

紧接着 Step 1 添加:

```js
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
```

- [ ] **Step 3: 修改组件卸载钩子**

找到原 `onBeforeUnmount(() => { if (recognition && isListening.value) recognition.stop() })`(Task 1 已删除),替换为:

```js
onBeforeUnmount(() => {
  cleanupRecording()
})
```

- [ ] **Step 4: 编译验证**

Run: `cd agrimind-web && npm run build`
Expected: BUILD SUCCESS,无未使用变量警告(`speechSupported` 已在 Task 1 移除引用)

- [ ] **Step 5: 提交**

```bash
git add agrimind-web/src/components/ChatInput.vue
git commit -m "feat(chat): ChatInput 接入 MediaRecorder 浏览器录音核心逻辑"
```

---

### Task 3: 改造 Mic 按钮模板,接入录音与录音中 UI

**Files:**
- Modify: `agrimind-web/src/components/ChatInput.vue`(template 工具栏部分)

- [ ] **Step 1: 改造 Mic 按钮**

找到原 Mic 按钮(约第 31-43 行):

```vue
<button
  v-if="speechSupported"
  class="btn-tool"
  :class="{ 'is-listening': isListening }"
  :title="isListening ? '停止录音' : '点击开始语音输入'"
  :disabled="disabled"
  type="button"
  @click="toggleListen"
>
  <component :is="isListening ? MicOff : Mic" :size="18" />
  <span v-if="isListening" class="mic-pulse" />
</button>
```

替换为:

```vue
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
```

- [ ] **Step 2: 删除 placeholderText 计算属性中的 isListening 分支**

找到 `placeholderText` 计算属性(约第 134-137 行):

```js
const placeholderText = computed(() => {
  if (isListening.value) return '正在聆听...'
  return props.placeholder
})
```

替换为:

```js
const placeholderText = computed(() => {
  return props.placeholder
})
```

- [ ] **Step 3: 删除 textarea 下的 interim-hint 与 .actions 中的录音中提示**

找到 textarea 下的:

```vue
<span v-if="isListening && interimText" class="interim-hint">{{ interimText }}</span>
```

整行删除。

找到 `.actions` 内:

```vue
<span class="hint">
  <template v-if="isListening">识别中... 再次点击麦克风停止</template>
  <template v-else>Enter 发送 / Shift+Enter 换行</template>
</span>
```

替换为:

```vue
<span class="hint">
  <template v-if="isRecording">录音中... {{ formatDuration(recordingTime) }} / 1:00</template>
  <template v-else>Enter 发送 / Shift+Enter 换行</template>
</span>
```

- [ ] **Step 4: 编译验证**

Run: `cd agrimind-web && npm run build`
Expected: BUILD SUCCESS,无错误无警告

- [ ] **Step 5: 提交**

```bash
git add agrimind-web/src/components/ChatInput.vue
git commit -m "feat(chat): Mic 按钮升级为录音,录音中显示倒计时"
```

---

### Task 4: 改造 CSS — `is-listening` → `is-recording`,增加录音计时样式

**Files:**
- Modify: `agrimind-web/src/components/ChatInput.vue`(`<style scoped lang="scss">`)

- [ ] **Step 1: 改造 .btn-tool.is-listening 样式**

找到 `.btn-tool` 内的 `&.is-listening { ... }` 块(约第 436-441 行):

```scss
&.is-listening {
  background: var(--agri-clay);
  color: var(--agri-cream);
  border-color: var(--agri-clay);
  animation: mic-pulse-bg 1.2s ease-in-out infinite;
}
```

替换为:

```scss
&.is-recording {
  background: var(--agri-clay);
  color: var(--agri-cream);
  border-color: var(--agri-clay);
  animation: mic-pulse-bg 1.2s ease-in-out infinite;
}
```

- [ ] **Step 2: 删除 .interim-hint 样式**

找到 `.interim-hint { ... }` 块(约第 377-383 行),整段删除:

```scss
.interim-hint {
  font-size: 12px;
  color: var(--agri-text-muted);
  margin-top: 4px;
  font-style: italic;
  min-height: 16px;
}
```

- [ ] **Step 3: 重命名 .mic-pulse → .rec-timer,修改为倒计时文字**

找到 `.mic-pulse { ... }`(约第 443-453 行)整段:

```scss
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
```

替换为:

```scss
.rec-timer {
  position: absolute;
  bottom: -6px;
  left: 50%;
  transform: translateX(-50%);
  font-size: 9px;
  font-weight: 700;
  color: var(--agri-clay);
  background: var(--agri-cream);
  border: 1px solid var(--agri-clay);
  border-radius: 8px;
  padding: 0 4px;
  line-height: 12px;
  white-space: nowrap;
  pointer-events: none;
}
```

- [ ] **Step 4: 删除 .mic-pulse-dot 动画(不再使用)**

找到 `@keyframes mic-pulse-dot { ... }`(约第 458-461 行),整段删除。

- [ ] **Step 5: 编译验证**

Run: `cd agrimind-web && npm run build`
Expected: BUILD SUCCESS

- [ ] **Step 6: 提交**

```bash
git add agrimind-web/src/components/ChatInput.vue
git commit -m "style(chat): Mic 按钮录音中样式(.is-recording + rec-timer 倒计时)"
```

---

### Task 5: 端到端 MCP 验证

**前置:**
- 后端已启动 `http://localhost:8080`
- 前端 dev server 启动 `npm run dev` → `http://localhost:5173`
- 用户已登录(有有效 token)

- [ ] **Step 1: 打开聊天页**

使用 MCP 浏览器 navigate 到 `http://localhost:5173/chat`(或实际聊天页路径,见 AppLayout 路由)。

Expected: 页面正常加载,显示 ChatSidebar + ChatInput + 历史消息。

- [ ] **Step 2: 截图工具栏,确认按钮布局**

使用 MCP 浏览器 take_screenshot,聚焦 ChatInput 工具栏。

确认:
- Mic 按钮存在(无 FileAudio 按钮)
- Image 按钮存在
- 录音中状态、倒计时样式与设计一致

- [ ] **Step 3: 测试录音(可交互浏览器)**

使用 MCP 浏览器 click Mic 按钮,允许麦克风权限(用户授权),说几句话,再次 click Mic 停止。

确认:
- 录音中按钮变红、显示倒计时(0:0X)
- 停止后附件区出现"语音 0:0X"卡片带 audio 播放器
- 倒计时正常推进

- [ ] **Step 4: 测试发送(验证后端路由)**

在 ChatInput 中输入文字"请帮我识别这段语音"或只发送语音附件,点击发送。

确认:
- AI 回复基于语音内容(从后端日志可见 model=qwen3.5-omni-flash)
- 录音音频在 ChatMessage 中可播放

- [ ] **Step 5: 测试 60 秒自动停止(可选,可用代码模拟)**

临时把 `setTimeout(stopRecording, 60000)` 改为 `setTimeout(stopRecording, 5000)`,在浏览器中 click Mic → 等 5 秒 → 应自动停止并上传。

测试完成后还原为 60000。

- [ ] **Step 6: 提交并归档**

```bash
git status  # 应无变更
git log --oneline -8  # 应看到 4 个新提交
```

如无变更,可手动写一个总结 commit(可选):

```bash
git commit --allow-empty -m "test(chat): 语音消息端到端验证通过(MCP browser)"
```

---

## Self-Review Checklist

- [x] **Spec coverage:**
  - 删除 Web Speech API → Task 1 ✓
  - 删除 FileAudio 按钮 → Task 1 ✓
  - MediaRecorder 录音 + 60s 自动停止 → Task 2 ✓
  - 浏览器兼容降级(`recordingSupported`) → Task 2 + Task 3 ✓
  - 麦克风权限提示 → Task 2 ✓
  - 附件结构扩展 `duration` → Task 2 ✓
  - 录音中 UI(脉冲 + 倒计时) → Task 3 + Task 4 ✓
  - 端到端 MCP 验证 → Task 5 ✓
  - 后端零改动 → 全文无后端任务 ✓

- [x] **Placeholder scan:** 无 TBD/TODO/模糊描述。每个 Step 都有具体代码或命令。

- [x] **Type consistency:**
  - `recordingSupported`(Task 2 定义,Task 3 引用)→ 一致
  - `isRecording` / `recordingTime` / `formatDuration` → Task 2 定义,Task 3 模板 + Task 4 CSS 引用 → 一致
  - `toggleRecording` / `startRecording` / `stopRecording` / `cleanupRecording` / `handleRecordingStop` → Task 2 定义,Task 3 `@click` 引用,Task 2 内部互相调用 → 一致
  - `attachments` 元素 `duration` / `name` / `mimeType` 字段 → Task 2 push 使用,前端展示用 `name` 显示"语音 0:23" → 一致

- [x] **Scope check:** 单一前端改动,5 个 Task 全部聚焦 ChatInput.vue,无需拆分多 spec/多 plan。
