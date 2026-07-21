<template>
  <el-dialog
    v-model="visible"
    :show-close="true"
    width="auto"
    class="image-preview"
    align-center
    @close="handleClose"
  >
    <div class="preview-wrap">
      <button class="preview-nav prev" @click="prev" v-if="images.length > 1">
        <ChevronLeft :size="24" />
      </button>
      <img :src="imgUrl(images[current])" alt="" class="preview-img" />
      <button class="preview-nav next" @click="next" v-if="images.length > 1">
        <ChevronRight :size="24" />
      </button>
      <div v-if="images.length > 1" class="preview-counter">
        {{ current + 1 }} / {{ images.length }}
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'
import { imgUrl } from '@/utils/format'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  images: { type: Array, default: () => [] },
  index: { type: Number, default: 0 }
})
const emit = defineEmits(['update:modelValue'])

const visible = computed({
  get: () => props.modelValue,
  set: v => emit('update:modelValue', v)
})

const current = ref(0)
watch(() => props.index, v => { current.value = v }, { immediate: true })
watch(visible, v => { if (v) current.value = props.index })

const prev = () => {
  current.value = (current.value - 1 + props.images.length) % props.images.length
}
const next = () => {
  current.value = (current.value + 1) % props.images.length
}
const handleClose = () => { current.value = 0 }
</script>

<style scoped lang="scss">
.preview-wrap {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}
.preview-img {
  max-width: 80vw;
  max-height: 80vh;
  object-fit: contain;
  border-radius: var(--agri-radius-md);
}
.preview-nav {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  background: rgba(58, 46, 31, 0.6);
  color: var(--agri-cream);
  border: none;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background .2s;
  &.prev { left: 12px; }
  &.next { right: 12px; }
  &:hover { background: rgba(58, 46, 31, 0.85); }
}
.preview-counter {
  position: absolute;
  bottom: 16px;
  left: 50%;
  transform: translateX(-50%);
  background: rgba(58, 46, 31, 0.7);
  color: var(--agri-cream);
  padding: 4px 12px;
  border-radius: var(--agri-radius-pill);
  font-size: 13px;
}
</style>
