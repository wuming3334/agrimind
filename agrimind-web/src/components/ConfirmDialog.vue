<template>
  <el-dialog
    v-model="visible"
    :title="title"
    width="420px"
    align-center
    class="confirm-dialog"
  >
    <div class="confirm-body">
      <div class="confirm-icon" :class="`confirm-icon--${type}`">
        <component :is="iconComp" :size="22" />
      </div>
      <div class="confirm-text">
        <div class="confirm-message">{{ message }}</div>
        <div v-if="desc" class="confirm-desc">{{ desc }}</div>
      </div>
    </div>
    <template #footer>
      <el-button @click="handleCancel">{{ cancelText }}</el-button>
      <el-button
        :type="type === 'danger' ? 'danger' : 'primary'"
        @click="handleConfirm"
      >
        {{ confirmText }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed } from 'vue'
import { AlertTriangle, HelpCircle, Info } from 'lucide-vue-next'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  title: { type: String, default: '请确认' },
  message: { type: String, required: true },
  desc: { type: String, default: '' },
  type: { type: String, default: 'warning' }, // warning | danger | info
  confirmText: { type: String, default: '确定' },
  cancelText: { type: String, default: '取消' }
})
const emit = defineEmits(['update:modelValue', 'confirm', 'cancel'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})

const iconComp = computed(() => {
  if (props.type === 'danger') return AlertTriangle
  if (props.type === 'info') return Info
  return HelpCircle
})

const handleConfirm = () => {
  emit('confirm')
  visible.value = false
}
const handleCancel = () => {
  emit('cancel')
  visible.value = false
}
</script>

<style scoped lang="scss">
.confirm-body {
  display: flex;
  gap: 16px;
  align-items: flex-start;
  padding: 8px 4px;
}
.confirm-icon {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;

  &--warning { background: rgba(200, 155, 61, 0.12); color: #C89B3D; }
  &--danger  { background: rgba(184, 85, 61, 0.12);  color: var(--agri-clay); }
  &--info    { background: rgba(107, 122, 143, 0.12); color: #6B7A8F; }
}
.confirm-message {
  font-size: 15px;
  font-weight: 500;
  color: var(--agri-text);
  line-height: 1.5;
}
.confirm-desc {
  font-size: 13px;
  color: var(--agri-text-muted);
  margin-top: 4px;
  line-height: 1.5;
}
</style>
