# AI 语音消息(浏览器内录音)- 设计 Spec

> **For agentic workers:** 本 spec 配合实施计划 `2026-07-07-ai-voice-record-impl.md` 实施。
> 上游 spec: `2026-07-07-ai-multimodal-chat-design.md`(多模态整体设计)

## 目标

在已有"音频文件上传"基础上,把 AI 聊天输入框的 Mic 按钮从"Web Speech API 语音转文字"升级为"浏览器内录音 + 发送音频附件",实现类微信语音消息的体验。点一下录音,再点一下停止,音频自动上传并作为附件随消息发送给多模态 AI 识别。

## 范围(Scope)

### 包含
- `ChatInput.vue` Mic 按钮行为升级
- 浏览器内录音(MediaRecorder API)
- 录音倒计时与 60 秒自动停止
- 音频文件自动上传并加入附件区
- 浏览器兼容性降级(MediaRecorder/getUserMedia 不支持时按钮隐藏)
- 麦克风权限被拒绝的错误提示
- 移除原"音频文件选择"按钮(FileAudio)与相关代码
- 移除原 Web Speech API 实时语音转文字逻辑
- 附件区语音条目显示时长(0:23 格式)
- 附件结构扩展 `duration` 字段(用于前端展示)

### 不包含
- 后端 `/api/upload/audio` 接口改造(已支持 `audio/webm`,无需改动)
- 后端 `chat_message` 表结构改造(已有 `attachments` 字段)
- 消息列表/详情展示改造(沿用 `ChatMessage.vue` 现有 audio 渲染)
- 录音中"取消"手势(如上滑取消)- 首版不实现
- 语音消息波形图/可视化- 首版不实现
- 移动端原生录音 API- 暂用 Web MediaRecorder

## 关键决策

| 决策点 | 选定方案 | 理由 |
|--------|---------|------|
| 触发方式 | 点按式(单击开始/单击停止) | 与现有 Mic 按钮行为一致,门槛低 |
| 时长上限 | 60 秒(到时自动停止) | 对话场景避免超长语音,降低误操作 |
| 音频编码 | 优先 `audio/webm;codecs=opus`,降级 `audio/mp4`,再降级 `audio/webm` | webm/opus 体积小(~1KB/s),兼容主流浏览器 |
| 上传策略 | 录音停止后自动上传 | 用户无感,减少步骤 |
| 按钮位置 | 保持原 Mic 按钮位置(输入框左侧第 1 个) | 不改变工具栏布局 |
| 原 FileAudio 按钮 | 移除 | 用户明确要求"而非上传音频" |
| 原 Web Speech 逻辑 | 移除 | Mic 按钮升级为录音,职责单一 |
| 麦克风权限拒绝 | `ElMessage.error` 提示并保持待机 | 与现有 `not-allowed` 错误处理一致 |

## 架构

### 前端

```
ChatInput.vue
├─ Mic 按钮(升级)
│   ├─ 待机:显示 <Mic> 图标
│   ├─ 录音中:显示 <MicOff> + 倒计时 + 红色脉冲
│   └─ 不可用:浏览器不支持时整按钮隐藏
├─ 图片按钮(保留,不变)
├─ FileAudio 按钮(删除)
├─ 附件预览区(扩展)
│   ├─ 图片缩略图(沿用)
│   └─ 语音卡片: 🎙️ + 时长 + audio 播放器 + ×
└─ 录音服务(新增,模块内私有)
    ├─ startRecording()   获取麦克风流 + 创建 MediaRecorder
    ├─ stopRecording()    停止 + 触发 ondataavailable 收集 + onstop 上传
    ├─ tickRecording()    1s 倒计时
    └─ autoStopRecording() 60s 到时自动停止
```

### 数据流

```
[点击 Mic]
   ↓
navigator.mediaDevices.getUserMedia({ audio: true })
   ↓ (拿到 MediaStream)
new MediaRecorder(stream, { mimeType })
   ↓
mediaRecorder.start() → audioChunks = []
   ↓
[每 1s tick] recordingTime++
[60s 到时] autoStop
   ↓
[用户再次点击 Mic] mediaRecorder.stop()
   ↓
[onstop 回调] 合并 audioChunks → Blob
   ↓
new File([blob], `voice-${ts}.webm`, { type: mimeType })
   ↓
uploadAudio(file) → { data: { url } }
   ↓
attachments.push({ type: 'audio', url, name, duration })
   ↓
[用户点发送] emit('send', { content, imageUrls, audioUrls })
   ↓
ChatService.sendMessage() → 多模态模型识别
```

## 接口/字段变更

### 1. 前端附件结构扩展(`attachments` 数组元素)

```js
// 现有
{ type: 'audio', url: 'https://...', name: 'xxx.webm' }

// 扩展后
{
  type: 'audio',
  url: 'https://...',
  name: '语音 0:23',       // 显示用
  duration: 23,             // 秒,精确到整数,前端展示用
  mimeType: 'audio/webm'    // 可选,调试用
}
```

**说明**:`duration` 仅供前端展示使用,后端持久化仍由 `attachments` JSON 整体保存(原 `chat_message.attachments` 字段已是 TEXT JSON)。后端不做 schema 变更。

### 2. `ChatInput.vue` 行为变更

| 项 | 旧行为 | 新行为 |
|----|-------|-------|
| Mic 按钮 | Web Speech API,实时识别文字注入 textarea | MediaRecorder 录音,生成音频附件 |
| FileAudio 按钮 | 触发文件 input,选本地音频 | 移除 |
| 录音中 | 无此状态 | 显示 MicOff + 倒计时 + 红色脉冲 |
| 录音超时 | 无限制 | 60 秒自动停止 |
| 语音条目 | 显示 `name`(文件名) | 显示 `语音 0:23`(格式化时长) |
| 浏览器兼容 | 探测 `SpeechRecognition` | 探测 `MediaRecorder` + `getUserMedia` |
| 麦克风权限 | `not-allowed` 弹 ElMessage | 同上,文案不变 |

### 3. `ChatMessage.vue` 行为(沿用,无需修改)

用户消息的 audio 附件已经通过 `<audio :src="u" controls preload="metadata" />` 渲染。语音消息直接复用,无需改动。

## 兼容性

### 浏览器兼容矩阵

| 浏览器 | MediaRecorder | getUserMedia | 行为 |
|--------|--------------|--------------|------|
| Chrome 49+ | ✅ | ✅ | 正常录音,webm/opus |
| Edge 79+ | ✅ | ✅ | 正常录音,webm/opus |
| Firefox 25+ | ✅ | ✅ | 正常录音,webm/opus |
| Safari 14.1+ | ✅(仅 mp4) | ✅ | 录音,mp4 格式 |
| Safari < 14.1 | ❌ | ✅ | 按钮隐藏 |
| 旧 IE/其他 | ❌ | ❌ | 按钮隐藏 |

### 降级策略

```js
const recordingSupported = ref(false)
// 仅在浏览器环境执行
if (typeof window !== 'undefined') {
  recordingSupported.value = !!(
    window.MediaRecorder &&
    navigator.mediaDevices?.getUserMedia
  )
}
```

不支持时 `<button v-if="recordingSupported">` 整按钮不渲染。

## 实现要点

### 1. 录音核心代码

```js
// 录音状态
const isRecording = ref(false)
const recordingTime = ref(0) // 秒
const recordingSupported = ref(!!(window.MediaRecorder && navigator.mediaDevices?.getUserMedia))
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
      ElMessage.error('无法访问麦克风: ' + (err.message || '未知错误'))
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
  mediaRecorder.ondataavailable = (e) => { if (e.data.size) audioChunks.push(e.data) }
  mediaRecorder.onstop = handleRecordingStop
  mediaRecorder.onerror = (e) => {
    ElMessage.error('录音出错: ' + (e.error?.name || '未知错误'))
    cleanupRecording()
  }

  mediaRecorder.start()
  isRecording.value = true
  recordingTime.value = 0
  recordingTimer = setInterval(() => recordingTime.value++, 1000)
  recordingMaxTimer = setTimeout(stopRecording, 60000)
}

const stopRecording = () => {
  if (mediaRecorder && mediaRecorder.state !== 'inactive') {
    mediaRecorder.stop()
  }
  // cleanup 在 onstop 回调中执行
}

const handleRecordingStop = async () => {
  const mimeType = mediaRecorder?.mimeType || 'audio/webm'
  const blob = new Blob(audioChunks, { type: mimeType })
  const ext = mimeType.includes('mp4') ? 'm4a' : 'webm'
  const file = new File([blob], `voice-${Date.now()}.${ext}`, { type: mimeType })

  const duration = recordingTime.value

  // 立即停止计时和 UI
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

onBeforeUnmount(() => {
  cleanupRecording()
})
```

### 2. UI 状态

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

录音中样式:复用 `is-listening` 同款脉冲动画(改名 `is-recording`)。

### 3. 删除项

```js
// === 以下代码全部删除 ===
const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition
const speechSupported = ref(!!SpeechRecognition)
const isListening = ref(false)
const interimText = ref('')
let recognition = null
if (SpeechRecognition) { /* ... */ }
const toggleListen = () => { /* ... */ }
// 按钮上的 :class="{ 'is-listening': isListening }"
// 按钮上的 :title="isListening ? '停止录音' : '点击开始语音输入'"
// placeholderText 计算属性(去掉 isListening 分支)
// interim-hint 元素
// FileAudio 按钮
// audioInputRef
// pickAudio / onAudioPicked
// audioUrlCount 限制相关(3 段)
// audio 附件展示中的 FileAudio 名称(改用自定义 name)
// .is-listening 样式 → 改为 .is-recording
```

## 验收标准

1. ✅ 浏览器支持时,ChatInput 工具栏显示 Mic 按钮(无 FileAudio 按钮)
2. ✅ 浏览器不支持时,整个 Mic 按钮隐藏(不影响其他按钮)
3. ✅ 点击 Mic 按钮 → 浏览器请求麦克风权限
4. ✅ 用户同意权限后开始录音,按钮变为红色脉冲 + 显示倒计时
5. ✅ 再次点击 Mic 按钮 → 停止录音 → 附件区出现"语音 0:23"卡片
6. ✅ 60 秒到时自动停止(无需用户操作)
7. ✅ 用户拒绝麦克风权限 → 红色 ElMessage 提示
8. ✅ 录音中刷新页面/路由切换 → 麦克风流自动释放(无泄漏)
9. ✅ 发送带语音的消息 → 后端日志显示路由到 Omni 模型 → AI 基于语音内容回复
10. ✅ 历史会话(纯图片/纯文本/旧音频文件)正常显示不受影响

## 测试要点

### 静态
- `npm run build` 通过,无 Vue/TS 编译错误
- 无未使用变量警告(Web Speech 相关代码彻底清除)

### 端到端(MCP browser)
- 打开聊天页 → 看到工具栏只剩 Mic + Image 两个按钮
- 点击 Mic → 浏览器权限弹窗 → 允许 → 看到录音中状态
- 说话(任意音频) → 几秒后点击 Mic 停止
- 看到附件区出现语音卡片,显示"语音 0:0X"
- 点击发送 → AI 回复基于语音内容

### 边界
- 60 秒到时自动停止(可手动缩短定时器测试)
- 多次连续录音(确认 chunks 不残留)
- 录音中关闭页面 → 麦克风指示灯熄灭
- 拒绝麦克风权限 → ElMessage 提示

## 风险与缓解

| 风险 | 影响 | 缓解 |
|------|------|------|
| HTTPS 要求 | `getUserMedia` 仅在 HTTPS 或 localhost 可用 | 开发环境用 localhost,生产已部署 HTTPS |
| 用户拒绝权限 | 无法录音 | 友好 ElMessage 提示 |
| 录音中刷新页面 | 麦克风流泄漏 | `onBeforeUnmount` 释放 tracks |
| 60 秒超时与用户预期不符 | 用户想录更长 | 后期可放开限制或配置化 |
| iOS Safari 仅支持 mp4 | 后端需识别 .m4a | 后端白名单已有 audio/m4a,无需改 |
| 大文件上传慢 | 录音 60 秒 ~1MB(webm/opus),影响小 | 上传时显示 loading(沿用现有错误处理) |

## 实施任务清单(摘要)

实施计划将在 `writing-plans` skill 阶段展开,此处仅列出概览:

1. 备份并删除 ChatInput.vue 中的 Web Speech API 全部代码
2. 备份并删除 ChatInput.vue 中的 FileAudio 按钮与音频选择代码
3. 新增 MediaRecorder 录音服务状态/函数
4. 改造 Mic 按钮的模板和行为
5. 扩展附件结构支持 `duration` 字段
6. 改造录音中 UI(脉冲动画 + 倒计时)
7. 浏览器兼容降级
8. 端到端 MCP 验证
