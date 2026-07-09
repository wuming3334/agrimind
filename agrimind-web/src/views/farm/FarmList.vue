<template>
  <div class="farm-list">
    <div class="head-row">
      <div>
        <span class="agri-eyebrow">
          <Wheat :size="14" /> 我的农场
        </span>
        <h1 class="agri-page-title">农场管理</h1>
        <p class="agri-page-subtitle">把每一块地都记录在案,看着它们慢慢成长</p>
      </div>
      <div class="head-actions">
        <el-button
          :type="batchMode ? 'primary' : 'default'"
          @click="toggleBatchMode"
        >
          <ListChecks :size="14" style="margin-right:4px" />
          {{ batchMode ? '退出批量' : '批量管理' }}
        </el-button>
        <el-input
          v-model="keyword"
          placeholder="搜索农场名称或地址"
          clearable
          style="width: 240px"
          @input="onKeywordInput"
        >
          <template #prefix><Search :size="14" /></template>
        </el-input>
        <el-button type="primary" size="large" @click="openCreate">
          <Plus :size="16" style="margin-right:6px" /> 新增农场
        </el-button>
      </div>

      <transition name="fade">
        <div v-if="batchMode" class="batch-bar">
          <span class="batch-bar__hint">已选 {{ selectedIds.length }} 个农场</span>
          <el-button text @click="selectedIds = []">清空选择</el-button>
          <el-button
            type="danger"
            :icon="Trash2"
            :disabled="!selectedIds.length"
            @click="handleBatchDelete"
          >批量删除 ({{ selectedIds.length }})</el-button>
        </div>
      </transition>
    </div>

    <div v-loading="loading">
      <div v-if="farms.length" class="farm-grid">
        <div
          v-for="f in farms"
          :key="f.id"
          class="farm-card agri-stagger"
          :class="{ 'farm-card--batch': batchMode }"
          @click="batchMode ? null : $router.push(`/farm/detail/${f.id}`)"
        >
          <div v-if="batchMode" class="farm-card__check" @click.stop>
            <el-checkbox
              :model-value="selectedIds.includes(f.id)"
              @change="checked => toggleSelect(f.id, checked)"
            />
          </div>
          <div class="farm-thumb" :class="{ 'has-img': f.imageUrl }">
            <img v-if="f.imageUrl" :src="imgUrl(f.imageUrl)" :alt="f.name" />
            <MapPin v-else :size="32" />
            <div class="farm-area">
              {{ f.area ? f.area + ' 亩' : '未填写' }}
            </div>
          </div>
          <div class="farm-body">
            <h3 class="farm-name">{{ f.name }}</h3>
            <p class="farm-addr">
              <MapPin :size="12" />
              {{ f.address || '暂无地址' }}
            </p>
            <p v-if="f.description" class="farm-desc">{{ f.description }}</p>
          </div>
          <div class="farm-foot">
            <span class="farm-time">创建于 {{ fmtDate(f.createTime) }}</span>
            <div v-if="!batchMode" class="farm-actions">
              <button @click.stop="openEdit(f)"><Pencil :size="14" /></button>
              <button @click.stop="handleDelete(f)"><Trash2 :size="14" /></button>
            </div>
          </div>
        </div>
      </div>

      <EmptyState
        v-else-if="!loading"
        :icon="Wheat"
        title="还没有农场"
        desc="从创建第一个农场开始,记录每一块土地的故事"
      >
        <el-button type="primary" @click="openCreate">
          <Plus :size="14" style="margin-right:6px" /> 创建第一个农场
        </el-button>
      </EmptyState>
    </div>

    <!-- 表单弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑农场' : '新增农场'"
      width="520px"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="农场封面图(可选)">
          <div class="cover-upload">
            <div v-if="form.imageUrl" class="cover-preview">
              <img :src="imgUrl(form.imageUrl)" alt="农场封面" />
              <div class="cover-mask">
                <button type="button" @click="form.imageUrl = ''">移除</button>
              </div>
            </div>
            <el-upload
              v-else
              class="cover-uploader"
              :show-file-list="false"
              :before-upload="beforeCoverUpload"
              :http-request="handleCoverUpload"
            >
              <div class="cover-uploader-placeholder">
                <ImagePlus :size="22" />
                <span>点击上传封面</span>
              </div>
            </el-upload>
          </div>
        </el-form-item>
        <el-form-item label="农场名称" prop="name">
          <el-input v-model="form.name" placeholder="例如:东边那块水田" maxlength="100" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="form.address" placeholder="农场所在地址" maxlength="255" />
        </el-form-item>
        <el-form-item label="地图定位">
          <div class="location-row">
            <div class="location-info">
              <MapPin :size="14" class="loc-ico" />
              <span v-if="form.longitude && form.latitude" class="loc-text">
                {{ Number(form.longitude).toFixed(4) }}, {{ Number(form.latitude).toFixed(4) }}
              </span>
              <span v-else class="loc-text loc-text--muted">未定位(可选)</span>
            </div>
            <div class="location-actions">
              <el-button size="small" @click="openPicker">
                <MapPin :size="12" style="margin-right:4px" />
                {{ form.longitude ? '重新定位' : '地图定位' }}
              </el-button>
              <el-button
                v-if="form.longitude"
                size="small"
                text
                type="danger"
                @click="clearLocation"
              >
                清除
              </el-button>
            </div>
          </div>
        </el-form-item>
        <el-form-item label="面积(亩)">
          <el-input-number v-model="form.area" :min="0" :precision="2" controls-position="right" style="width:100%" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="土壤、灌溉、备注等" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 地图定位弹窗 -->
    <MapPicker
      v-model="pickerVisible"
      :initial="pickerInitial"
      @pick="handlePick"
    />
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Pencil, Trash2, Wheat, MapPin, ImagePlus, Search, ListChecks } from 'lucide-vue-next'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listFarms, createFarm, updateFarm, deleteFarm, batchDeleteFarms } from '@/api/farm'
import { uploadImage } from '@/api/upload'
import { fmtDate, imgUrl } from '@/utils/format'
import EmptyState from '@/components/EmptyState.vue'
import MapPicker from '@/components/MapPicker.vue'

const router = useRouter()
const farms = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const isEdit = ref(false)
const formRef = ref(null)
const keyword = ref('')
const batchMode = ref(false)
const selectedIds = ref([])
let searchTimer = null

// 地图定位弹窗
const pickerVisible = ref(false)
const pickerInitial = computed(() => {
  if (form.longitude && form.latitude) {
    return {
      longitude: Number(form.longitude),
      latitude: Number(form.latitude),
      address: form.address
    }
  }
  return null
})

const form = reactive({
  id: null,
  name: '',
  address: '',
  area: null,
  longitude: null,
  latitude: null,
  imageUrl: '',
  description: ''
})

const rules = {
  name: [
    { required: true, message: '请输入农场名称', trigger: 'blur' },
    { max: 100, message: '名称最多 100 字符', trigger: 'blur' }
  ]
}

const onKeywordInput = () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    fetchList()
  }, 300)
}

const fetchList = async () => {
  loading.value = true
  try {
    const { data } = await listFarms(keyword.value)
    farms.value = data
  } catch (e) {} finally {
    loading.value = false
  }
}

const openCreate = () => {
  isEdit.value = false
  Object.assign(form, {
    id: null,
    name: '',
    address: '',
    area: null,
    longitude: null,
    latitude: null,
    imageUrl: '',
    description: ''
  })
  dialogVisible.value = true
}

const openEdit = (f) => {
  isEdit.value = true
  Object.assign(form, {
    id: f.id,
    name: f.name,
    address: f.address || '',
    area: f.area,
    longitude: f.longitude,
    latitude: f.latitude,
    imageUrl: f.imageUrl || '',
    description: f.description || ''
  })
  dialogVisible.value = true
}

const openPicker = () => {
  pickerVisible.value = true
}

const handlePick = ({ address, longitude, latitude }) => {
  form.longitude = longitude
  form.latitude = latitude
  // 若地址为空, 用 POI 反查的地址填充
  if (!form.address && address) {
    form.address = address
  }
  ElMessage.success('已选择定位点')
}

const clearLocation = () => {
  form.longitude = null
  form.latitude = null
}

const beforeCoverUpload = (file) => {
  const isImg = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'].includes(file.type)
  if (!isImg) {
    ElMessage.error('仅支持 JPG/PNG/WebP/GIF 格式')
    return false
  }
  const lt5M = file.size / 1024 / 1024 < 5
  if (!lt5M) {
    ElMessage.error('图片大小不能超过 5MB')
    return false
  }
  return true
}

const handleCoverUpload = async (option) => {
  try {
    const { data } = await uploadImage(option.file)
    form.imageUrl = data.url
    ElMessage.success('封面已上传')
  } catch (e) {
    ElMessage.error('上传失败,请重试')
  }
}

const handleSave = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        name: form.name,
        address: form.address,
        area: form.area,
        longitude: form.longitude,
        latitude: form.latitude,
        imageUrl: form.imageUrl,
        description: form.description
      }
      if (isEdit.value) {
        await updateFarm(form.id, payload)
        ElMessage.success('农场已更新')
      } else {
        await createFarm(payload)
        ElMessage.success('农场已创建')
      }
      dialogVisible.value = false
      fetchList()
    } catch (e) {} finally {
      saving.value = false
    }
  })
}

const handleDelete = async (f) => {
  await ElMessageBox.confirm(
    `确定删除农场 "${f.name}" ?`,
    '删除农场',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
  try {
    await deleteFarm(f.id)
    ElMessage.success('农场已删除')
    fetchList()
  } catch (e) {}
}

const toggleBatchMode = () => {
  batchMode.value = !batchMode.value
  if (!batchMode.value) selectedIds.value = []
}

const toggleSelect = (id, checked) => {
  if (checked) {
    if (!selectedIds.value.includes(id)) selectedIds.value.push(id)
  } else {
    selectedIds.value = selectedIds.value.filter(x => x !== id)
  }
}

const handleBatchDelete = async () => {
  if (!selectedIds.value.length) return
  await ElMessageBox.confirm(
    `确认批量删除选中的 ${selectedIds.value.length} 个农场?\n有作物/记录关联的农场会被自动跳过。`,
    '批量删除农场',
    { type: 'error', confirmButtonText: '批量删除', cancelButtonText: '取消' }
  )
  try {
    const { data } = await batchDeleteFarms(selectedIds.value)
    const failedCount = data.failed?.length || 0
    ElMessage.success(`删除完成,成功 ${data.success} 个${failedCount ? `,跳过 ${failedCount} 个` : ''}`)
    if (failedCount) console.warn('批量删除农场跳过项:', data.failed)
    selectedIds.value = []
    batchMode.value = false
    await fetchList()
  } catch (e) {
    /* 用户取消或网络错 */
  }
}

fetchList()
</script>

<style scoped lang="scss">
.farm-list { padding-bottom: 32px; }
.location-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 8px 12px;
  background: var(--agri-beige);
  border: 1px dashed var(--agri-border);
  border-radius: var(--agri-radius-sm);
}
.location-info {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 1;
  min-width: 0;
}
.loc-ico {
  color: var(--agri-olive-dk);
  flex-shrink: 0;
}
.loc-text {
  font-family: monospace;
  font-size: 13px;
  color: var(--agri-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  &--muted {
    font-family: var(--agri-font-base, inherit);
    color: var(--agri-text-muted);
    font-style: italic;
  }
}
.location-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 32px;
}
.head-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.farm-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}
.farm-card {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  overflow: hidden;
  cursor: pointer;
  transition: transform .25s, box-shadow .25s;
  display: flex;
  flex-direction: column;
  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--agri-shadow-md);
  }
}
.farm-thumb {
  height: 120px;
  background: linear-gradient(135deg, var(--agri-olive) 0%, var(--agri-olive-dk) 100%);
  color: var(--agri-cream);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  position: relative;
  overflow: hidden;
  img {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    object-fit: cover;
    z-index: 0;
  }
  &.has-img .farm-area {
    position: absolute;
    right: 8px;
    bottom: 6px;
    z-index: 1;
    background: rgba(0, 0, 0, 0.45);
    color: #fff;
    padding: 3px 10px;
    border-radius: 999px;
    font-size: 12px;
    letter-spacing: 0.03em;
  }
}
.cover-upload { width: 100%; }
.cover-preview,
.cover-uploader {
  width: 100%;
  height: 140px;
  border-radius: var(--agri-radius-sm);
  overflow: hidden;
}
.cover-preview {
  position: relative;
  border: 1px solid var(--agri-border);
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    display: block;
  }
  .cover-mask {
    position: absolute;
    inset: 0;
    background: rgba(0, 0, 0, 0.45);
    display: flex;
    align-items: center;
    justify-content: center;
    opacity: 0;
    transition: opacity .2s;
  }
  &:hover .cover-mask { opacity: 1; }
  .cover-mask button {
    background: rgba(255, 255, 255, 0.95);
    border: none;
    padding: 6px 16px;
    border-radius: 4px;
    cursor: pointer;
    font-size: 12px;
    color: var(--agri-text);
    &:hover { background: #fff; }
  }
}
.cover-uploader {
  border: 1px dashed var(--agri-border);
  background: var(--agri-beige);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: border-color .2s;
  &:hover { border-color: var(--agri-olive-dk); }
  :deep(.el-upload) {
    width: 100%;
    height: 100%;
  }
}
.cover-uploader-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: var(--agri-text-muted);
  font-size: 12px;
}
.farm-area {
  font-size: 13px;
  color: rgba(245, 239, 224, 0.8);
  letter-spacing: 0.05em;
}
.farm-body {
  padding: 20px;
  flex: 1;
}
.farm-name {
  font-family: var(--agri-font-display);
  font-size: 20px;
  font-weight: 700;
  color: var(--agri-text);
  margin-bottom: 6px;
}
.farm-addr {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: var(--agri-text-muted);
  margin-bottom: 8px;
}
.farm-desc {
  font-size: 13px;
  color: var(--agri-text-soft);
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.farm-foot {
  padding: 12px 20px;
  border-top: 1px dashed var(--agri-border);
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.farm-time {
  font-size: 12px;
  color: var(--agri-text-muted);
}
.farm-actions {
  display: flex;
  gap: 4px;
  button {
    width: 28px;
    height: 28px;
    border: none;
    background: transparent;
    color: var(--agri-stone);
    border-radius: var(--agri-radius-xs);
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    transition: all .2s;
    &:hover {
      background: var(--agri-beige);
      color: var(--agri-olive-dk);
    }
  }
}
.batch-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  margin-bottom: 16px;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  &__hint {
    color: var(--agri-text-muted);
    font-size: 13px;
  }
}
.farm-card {
  position: relative;
  &--batch { cursor: default; }
  &__check {
    position: absolute;
    top: 8px;
    left: 8px;
    z-index: 2;
    background: rgba(255, 255, 255, 0.85);
    border-radius: var(--agri-radius-xs);
    padding: 2px 4px;
  }
}
.fade-enter-active, .fade-leave-active { transition: opacity .2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
