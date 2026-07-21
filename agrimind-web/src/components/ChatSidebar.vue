<template>
  <div class="chat-sidebar">
    <button class="new-btn" @click="$emit('new')">
      <Plus :size="16" />
      <span>开个新话题</span>
    </button>

    <div class="search">
      <Search :size="14" />
      <input v-model="keyword" placeholder="搜索话题..." />
    </div>

    <div class="session-list">
      <div v-if="!filtered.length" class="empty-hint">
        还没有对话,先开个新话题吧
      </div>
      <div
        v-for="s in filtered"
        :key="s.id"
        class="session"
        :class="{ 'session--active': s.id === activeId }"
        @click="$emit('select', s)"
      >
        <MessageCircle :size="14" class="session-ico" />
        <div class="session-body">
          <div class="session-title">{{ s.title }}</div>
          <div class="session-time">{{ fmtDateTime(s.updateTime) }}</div>
        </div>
        <button class="session-del" @click.stop="handleDelete(s)">
          <Trash2 :size="13" />
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { Plus, Search, MessageCircle, Trash2 } from 'lucide-vue-next'
import { ElMessageBox } from 'element-plus'
import { fmtDateTime } from '@/utils/format'

const props = defineProps({
  sessions: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null }
})
const emit = defineEmits(['new', 'select', 'delete'])

const keyword = ref('')
const filtered = computed(() => {
  if (!keyword.value.trim()) return props.sessions
  const k = keyword.value.toLowerCase()
  return props.sessions.filter(s => s.title?.toLowerCase().includes(k))
})

const handleDelete = async (s) => {
  await ElMessageBox.confirm(`确定删除话题 "${s.title}" ?`, '删除确认', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
  emit('delete', s)
}
</script>

<style scoped lang="scss">
.chat-sidebar {
  width: 280px;
  background: var(--agri-cream);
  border-right: 1px solid var(--agri-border);
  padding: 16px;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}
.new-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  padding: 12px;
  background: var(--agri-olive);
  color: var(--agri-cream);
  border: none;
  border-radius: var(--agri-radius-sm);
  font-size: 13px;
  font-weight: 600;
  transition: background .2s;
  &:hover { background: var(--agri-olive-dk); }
}
.search {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: var(--agri-beige);
  border-radius: var(--agri-radius-sm);
  margin-top: 12px;
  color: var(--agri-stone);
  input {
    border: none;
    background: transparent;
    outline: none;
    flex: 1;
    font-size: 13px;
    color: var(--agri-text);
  }
}
.session-list {
  flex: 1;
  overflow-y: auto;
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.empty-hint {
  text-align: center;
  color: var(--agri-text-muted);
  font-size: 12px;
  padding: 32px 12px;
}
.session {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: var(--agri-radius-sm);
  cursor: pointer;
  transition: background .15s;
  position: relative;
  &:hover { background: var(--agri-beige); }
  &--active {
    background: var(--agri-olive);
    color: var(--agri-cream);
    .session-time, .session-ico { color: rgba(245, 239, 224, 0.7); }
    .session-del { color: rgba(245, 239, 224, 0.7); }
  }
}
.session-ico {
  color: var(--agri-stone);
  flex-shrink: 0;
}
.session-body {
  flex: 1;
  min-width: 0;
}
.session-title {
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: inherit;
}
.session-time {
  font-size: 11px;
  color: var(--agri-text-muted);
  margin-top: 2px;
}
.session-del {
  background: transparent;
  border: none;
  color: var(--agri-stone);
  opacity: 0;
  transition: opacity .15s;
  padding: 4px;
  display: flex;
  &:hover { color: var(--agri-clay) !important; }
}
.session:hover .session-del { opacity: 1; }
</style>
