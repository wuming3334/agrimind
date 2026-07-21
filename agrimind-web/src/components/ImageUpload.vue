<template>
  <div class="image-uploader" :class="{ 'is-disabled': disabled }">
    <div class="upload-grid">
      <div
        v-for="(url, i) in modelValueList"
        :key="i"
        class="upload-item"
      >
        <img :src="imgUrl(url)" alt="" />
        <div v-if="!disabled" class="upload-mask">
          <button type="button" @click="handlePreview(i)">
            <Eye :size="16" />
          </button>
          <button type="button" @click="handleRemove(i)">
            <Trash2 :size="16" />
          </button>
        </div>
      </div>

      <label
        v-if="!disabled && modelValueList.length < limit"
        class="upload-trigger"
      >
        <input
          ref="inputRef"
          type="file"
          accept="image/jpeg,image/png,image/gif,image/webp"
          multiple
          class="upload-input"
          @change="handleChange"
        />
        <div class="trigger-inner" v-loading="uploading">
          <ImagePlus :size="22" />
          <span>添加图片</span>
          <span class="trigger-hint">{{ modelValueList.length }} / {{ limit }}</span>
        </div>
      </label>
    </div>

    <ImagePreview v-model="previewVisible" :images="modelValueList" :index="previewIndex" />
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ImagePlus, Eye, Trash2 } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'
import { uploadImage } from '@/api/upload'
import { imgUrl } from '@/utils/format'
import ImagePreview from './ImagePreview.vue'

const props = defineProps({
  modelValue: { type: [String, Array], default: '' },
  limit: { type: Number, default: 6 },
  disabled: { type: Boolean, default: false },
  maxSize: { type: Number, default: 5 } // MB
})
const emit = defineEmits(['update:modelValue', 'change'])

const inputRef = ref(null)
const uploading = ref(false)
const previewVisible = ref(false)
const previewIndex = ref(0)

// 统一为数组
const modelValueList = computed({
  get: () => {
    if (!props.modelValue) return []
    if (Array.isArray(props.modelValue)) return [...props.modelValue]
    return props.modelValue.split(',').filter(Boolean)
  },
  set: (val) => {
    if (Array.isArray(props.modelValue) || props.limit > 1) {
      emit('update:modelValue', val)
    } else {
      emit('update:modelValue', val.join(','))
    }
    emit('change', val)
  }
})

const handleChange = async (e) => {
  const files = Array.from(e.target.files || [])
  if (!files.length) return

  // 校验
  for (const f of files) {
    if (!f.type.startsWith('image/')) {
      ElMessage.error(`${f.name} 不是图片`)
      return
    }
    if (f.size > props.maxSize * 1024 * 1024) {
      ElMessage.error(`${f.name} 超过 ${props.maxSize}MB`)
      return
    }
  }
  if (modelValueList.value.length + files.length > props.limit) {
    ElMessage.warning(`最多上传 ${props.limit} 张`)
    return
  }

  uploading.value = true
  try {
    const urls = []
    for (const f of files) {
      const { data } = await uploadImage(f)
      urls.push(data.url)
    }
    modelValueList.value = [...modelValueList.value, ...urls]
    ElMessage.success('上传成功')
  } catch (e) {
    // 拦截器已处理
  } finally {
    uploading.value = false
    if (inputRef.value) inputRef.value.value = ''
  }
}

const handleRemove = (i) => {
  const arr = [...modelValueList.value]
  arr.splice(i, 1)
  modelValueList.value = arr
}

const handlePreview = (i) => {
  previewIndex.value = i
  previewVisible.value = true
}
</script>

<style scoped lang="scss">
.image-uploader { width: 100%; }
.upload-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(108px, 1fr));
  gap: 12px;
}
.upload-item {
  position: relative;
  aspect-ratio: 1;
  border-radius: var(--agri-radius-sm);
  overflow: hidden;
  background: var(--agri-beige-dk);
  border: 1px solid var(--agri-border);
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
}
.upload-mask {
  position: absolute;
  inset: 0;
  background: rgba(58, 46, 31, 0.55);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  opacity: 0;
  transition: opacity .2s;
  button {
    background: rgba(255, 252, 245, 0.95);
    color: var(--agri-olive-dk);
    border: none;
    border-radius: 50%;
    width: 32px;
    height: 32px;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    &:hover { background: var(--agri-cream); }
  }
}
.upload-item:hover .upload-mask { opacity: 1; }

.upload-trigger {
  aspect-ratio: 1;
  border: 1.5px dashed var(--agri-mist);
  border-radius: var(--agri-radius-sm);
  background: var(--agri-cream);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all .2s;
  &:hover {
    border-color: var(--agri-olive);
    background: var(--agri-beige);
  }
}
.upload-input { display: none; }
.trigger-inner {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  color: var(--agri-text-muted);
  font-size: 12px;
  span:first-of-type { font-weight: 500; color: var(--agri-text-soft); }
}
.trigger-hint {
  font-size: 11px;
  color: var(--agri-stone);
}
.is-disabled { opacity: 0.6; pointer-events: none; }
</style>
