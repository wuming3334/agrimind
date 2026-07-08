<template>
  <div class="chat-message" :class="`chat-message--${role}`">
    <div class="avatar">
      <img v-if="avatarUrl" :src="avatarUrl" alt="">
      <component v-else :is="avatarIcon" :size="18" />
    </div>
    <div class="body">
      <div class="meta">
        <span class="name">{{ role === 'user' ? '我' : 'AgriMind 助手' }}</span>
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
import { ref, computed } from 'vue'
import MarkdownIt from 'markdown-it'
import { Sprout, User } from 'lucide-vue-next'
import { ElImageViewer } from 'element-plus'

const props = defineProps({
  role: { type: String, required: true }, // user | assistant
  content: { type: String, default: '' },
  time: { type: String, default: '' },
  streaming: { type: Boolean, default: false },
  // pending: 等待首个 token
  // streaming: 正在流式接收
  // done / error / aborted: 已结束
  phase: { type: String, default: 'done' },
  userAvatar: { type: String, default: '' },
  imageUrls: { type: Array, default: () => [] },
  audioUrls: { type: Array, default: () => [] }
})

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
  typographer: true
})

const rendered = computed(() => {
  if (!props.content) return ''
  return md.render(props.content)
})

const avatarUrl = computed(() => props.role === 'user' ? props.userAvatar : '')
const avatarIcon = computed(() => props.role === 'user' ? User : Sprout)

const previewUrl = ref('')
const openPreview = (u) => { previewUrl.value = u }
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
</style>
