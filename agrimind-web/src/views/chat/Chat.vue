<template>
  <div class="chat-page">
    <ChatSidebar
      :sessions="chatStore.sessions"
      :active-id="chatStore.activeSessionId"
      @new="handleNew"
      @select="handleSelect"
      @delete="handleDelete"
    />

    <div class="chat-main">
      <div v-if="!chatStore.activeSessionId" class="chat-welcome">
        <div class="welcome-inner agri-fade-in">
          <div class="welcome-icon">
            <Sprout :size="56" />
          </div>
          <span class="agri-eyebrow">
            <MessageCircle :size="14" /> AI 农事问答
          </span>
          <h1 class="welcome-title">问问 AI 农事助手</h1>
          <p class="welcome-desc">
            从选种、施肥、灌溉到病虫害防治,AI 都能给你专业建议。<br>
            选一个左侧话题继续,或开个新话题。
          </p>
          <div class="suggest-grid">
            <button
              v-for="s in suggestions"
              :key="s.text"
              class="suggest-card"
              @click="handleQuickAsk(s.text)"
            >
              <component :is="s.icon" :size="20" />
              <div class="suggest-text">
                <div class="suggest-title">{{ s.title }}</div>
                <div class="suggest-sub">{{ s.text }}</div>
              </div>
            </button>
          </div>
        </div>
      </div>

      <template v-else>
        <div class="msg-list" ref="msgListRef">
          <div class="msg-list-inner">
            <template v-for="(item, i) in messageGroups" :key="i">
              <TimeDivider
                v-if="item.type === 'divider'"
                :text="item.text"
              />
              <ChatMessage
                v-else
                :role="item.msg.role"
                :content="item.msg.content"
                :time="item.msg.createTime"
                :streaming="item.msg.streaming"
                :phase="item.msg.phase"
                :user-avatar="userStore.avatar"
                :image-urls="item.msg.imageUrls || []"
                :audio-urls="item.msg.audioUrls || []"
              />
            </template>
          </div>
        </div>
        <ChatInput
          :disabled="chatStore.isStreaming"
          @send="handleSend"
          @stop="chatStore.stopStreaming"
        />
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch, nextTick } from 'vue'
import dayjs from 'dayjs'
import {
  Sprout, MessageCircle, Bug, Leaf, Droplets, Sun
} from 'lucide-vue-next'
import { useChatStore } from '@/stores/chat'
import { useUserStore } from '@/stores/user'
import ChatSidebar from '@/components/ChatSidebar.vue'
import ChatMessage from '@/components/ChatMessage.vue'
import ChatInput from '@/components/ChatInput.vue'
import TimeDivider from '@/components/TimeDivider.vue'
import { formatChatTime } from '@/utils/format'

const chatStore = useChatStore()
const userStore = useUserStore()
const msgListRef = ref(null)

const suggestions = [
  { icon: Bug,      title: '病虫害', text: '番茄叶子发黄,有虫洞,是什么病?怎么治?' },
  { icon: Leaf,     title: '种植技巧', text: '春季种什么蔬菜最容易管理?' },
  { icon: Droplets, title: '灌溉施肥', text: '水稻分蘖期怎么管水?' },
  { icon: Sun,      title: '农事时令', text: '立夏时节有哪些农事要点?' }
]

/** 同一时间窗口(默认 5 分钟)内的连续消息,合并为同一组,只显示一次时间分隔线 */
const GAP_MS = 5 * 60 * 1000

const messageGroups = computed(() => {
  const list = chatStore.messages
  const out = []
  for (let i = 0; i < list.length; i++) {
    const m = list[i]
    const prev = i > 0 ? list[i - 1] : null
    const need = !prev
      || dayjs(m.createTime).diff(dayjs(prev.createTime)) > GAP_MS
      || !dayjs(m.createTime).isSame(prev.createTime, 'day')
    if (need) {
      out.push({ type: 'divider', text: formatChatTime(m.createTime) })
    }
    out.push({ type: 'message', index: i, msg: m })
  }
  return out
})

const scrollToBottom = async () => {
  await nextTick()
  if (msgListRef.value) {
    msgListRef.value.scrollTop = msgListRef.value.scrollHeight
  }
}

watch(() => chatStore.messages.length, scrollToBottom)
watch(() => chatStore.messages[chatStore.messages.length - 1]?.content, scrollToBottom, { deep: true })

const handleNew = async () => {
  await chatStore.createNew('')
}

const handleSelect = async (s) => {
  await chatStore.selectSession(s.id)
  scrollToBottom()
}

const handleDelete = (s) => {
  chatStore.removeSession(s.id)
}

const handleSend = async (payload) => {
  if (!chatStore.activeSessionId) {
    await chatStore.createNew('')
  }
  await chatStore.sendMessage(payload)
  scrollToBottom()
}

const handleQuickAsk = async (text) => {
  await handleSend({ content: text, imageUrls: [], audioUrls: [] })
}

onMounted(() => {
  chatStore.fetchSessions()
})
</script>

<style scoped lang="scss">
.chat-page {
  display: flex;
  height: calc(100vh - var(--agri-navbar-h) - 64px);
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  overflow: hidden;
}
.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.chat-welcome {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}
.welcome-inner {
  max-width: 560px;
  text-align: center;
}
.welcome-icon {
  width: 100px;
  height: 100px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--agri-olive) 0%, var(--agri-olive-dk) 100%);
  color: var(--agri-cream);
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 24px;
}
.welcome-title {
  font-family: var(--agri-font-display);
  font-size: 32px;
  font-weight: 700;
  color: var(--agri-text);
  margin-bottom: 8px;
}
.welcome-desc {
  color: var(--agri-text-muted);
  font-size: 14px;
  line-height: 1.7;
  margin-bottom: 32px;
}
.suggest-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  text-align: left;
}
.suggest-card {
  background: var(--agri-beige);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-sm);
  padding: 14px;
  display: flex;
  align-items: flex-start;
  gap: 12px;
  cursor: pointer;
  transition: all .2s;
  color: var(--agri-olive-dk);
  &:hover {
    background: var(--agri-cream);
    border-color: var(--agri-olive);
    transform: translateY(-1px);
  }
}
.suggest-text {
  flex: 1;
}
.suggest-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--agri-text);
  margin-bottom: 2px;
}
.suggest-sub {
  font-size: 12px;
  color: var(--agri-text-muted);
  line-height: 1.5;
}

.msg-list {
  flex: 1;
  overflow-y: auto;
  padding: 24px 0;
}
.msg-list-inner {
  max-width: 920px;
  margin: 0 auto;
  padding: 0 24px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
</style>
