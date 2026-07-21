<template>
  <div class="farm-detail">
    <div class="back-row">
      <el-button text @click="$router.push('/farm/list')">
        <ChevronLeft :size="16" style="margin-right:4px" /> 返回农场列表
      </el-button>
    </div>

    <div v-if="farm" class="head-card agri-fade-in">
      <div class="head-left">
        <div class="thumb">
          <img v-if="farm.imageUrl" :src="imgUrl(farm.imageUrl)" :alt="farm.name" />
          <MapPin v-else :size="36" />
        </div>
        <div>
          <span class="agri-eyebrow">
            <Wheat :size="14" /> 农场详情
          </span>
          <h1 class="title">{{ farm.name }}</h1>
          <p class="meta">
            <MapPin :size="12" /> {{ farm.address || '未填写地址' }}
            <span class="divider">·</span>
            <span>{{ farm.area ? farm.area + ' 亩' : '未填写面积' }}</span>
          </p>
          <p v-if="farm.description" class="desc">{{ farm.description }}</p>
        </div>
      </div>
      <div class="head-right">
        <el-button @click="openEdit">
          <Pencil :size="14" style="margin-right:4px" /> 编辑
        </el-button>
        <el-button type="danger" @click="handleDelete">
          <Trash2 :size="14" style="margin-right:4px" /> 删除
        </el-button>
      </div>
    </div>

    <!-- 作物列表 -->
    <div class="section">
      <div class="section-head">
        <div>
          <h2 class="section-title">这块地种了什么</h2>
          <p class="section-sub">管理该农场下的所有作物档案</p>
        </div>
        <el-button type="primary" @click="openCropCreate">
          <Plus :size="14" style="margin-right:4px" /> 新增作物
        </el-button>
      </div>

      <div v-loading="loadingCrops">
        <div v-if="crops.length" class="crop-grid">
          <div
            v-for="c in crops"
            :key="c.id"
            class="crop-card agri-stagger"
          >
            <div class="crop-img">
              <img v-if="c.image" :src="imgUrl(c.image)" alt="">
              <Sprout v-else :size="32" />
            </div>
            <div class="crop-body">
              <h4>{{ c.name }}</h4>
              <p v-if="c.category" class="crop-cat">
                <Tag :size="11" /> {{ c.category }}
              </p>
              <p v-if="c.growthCycleDays" class="crop-cycle">
                生长周期 {{ c.growthCycleDays }} 天
              </p>
              <p v-if="c.description" class="crop-desc">{{ c.description }}</p>
            </div>
            <div class="crop-foot">
              <button @click="openCropEdit(c)"><Pencil :size="13" /></button>
              <button @click="handleCropDelete(c)"><Trash2 :size="13" /></button>
            </div>
          </div>
        </div>
        <EmptyState
          v-else-if="!loadingCrops"
          :icon="Sprout"
          title="还没有作物"
          desc="先添加作物档案,然后才能记录种植"
        >
          <el-button type="primary" @click="openCropCreate">
            <Plus :size="14" style="margin-right:4px" /> 添加作物
          </el-button>
        </EmptyState>
      </div>
    </div>

    <!-- 最近种植记录 -->
    <div class="section">
      <div class="section-head">
        <div>
          <h2 class="section-title">这块地最近的种植记录</h2>
          <p class="section-sub">查看该农场下所有的种植条目</p>
        </div>
        <el-button type="primary" @click="$router.push(`/farm/records/new?farmId=${farmId}`)">
          <Plus :size="14" style="margin-right:4px" /> 新增记录
        </el-button>
      </div>

      <el-table
        v-if="records.length"
        :data="records"
        stripe
        class="record-table"
      >
        <el-table-column prop="cropName" label="作物" width="120" />
        <el-table-column prop="plantingDate" label="种植时间" width="120">
          <template #default="{ row }">{{ fmtDate(row.plantingDate) }}</template>
        </el-table-column>
        <el-table-column prop="plantingArea" label="面积(亩)" width="100">
          <template #default="{ row }">{{ row.plantingArea ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="expectedYield" label="预期产量(kg)" width="120">
          <template #default="{ row }">{{ row.expectedYield ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="actualYield" label="实际产量(kg)" width="120">
          <template #default="{ row }">{{ row.actualYield ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="采收状态" width="100">
          <template #default="{ row }">
            <span class="status-tag" :class="`status--${getRecordStatus(row).key}`">
              {{ getRecordStatus(row).label }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button text @click="$router.push(`/farm/records/${row.id}/edit`)">
              <Pencil :size="12" style="margin-right:2px" /> 编辑
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <EmptyState
        v-else
        :icon="ListChecks"
        title="还没有种植记录"
        desc="新增一条种植记录,开始追踪这块地的产出"
      />
    </div>

    <!-- 农场编辑弹窗 -->
    <el-dialog v-model="farmDialog" title="编辑农场" width="520px">
      <el-form ref="farmFormRef" :model="farmForm" :rules="farmRules" label-position="top">
        <el-form-item label="农场名称" prop="name">
          <el-input v-model="farmForm.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="farmForm.address" maxlength="255" />
        </el-form-item>
        <el-form-item label="面积(亩)">
          <el-input-number v-model="farmForm.area" :min="0" :precision="2" controls-position="right" style="width:100%" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="farmForm.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="farmDialog = false">取消</el-button>
        <el-button type="primary" :loading="savingFarm" @click="saveFarm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 作物表单弹窗 -->
    <el-dialog v-model="cropDialog" :title="cropIsEdit ? '编辑作物' : '新增作物'" width="520px">
      <el-form ref="cropFormRef" :model="cropForm" :rules="cropRules" label-position="top">
        <el-form-item label="作物名称" prop="name">
          <el-input v-model="cropForm.name" placeholder="例如:水稻" maxlength="100" />
        </el-form-item>
        <el-form-item label="种类">
          <el-input v-model="cropForm.category" placeholder="粮食 / 蔬菜 / 水果 / 经济作物" maxlength="50" />
        </el-form-item>
        <el-form-item label="生长周期(天)">
          <el-input-number v-model="cropForm.growthCycleDays" :min="0" :max="999" style="width:100%" />
        </el-form-item>
        <el-form-item label="作物图片">
          <ImageUpload v-model="cropForm.image" :limit="1" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="cropForm.description" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="cropDialog = false">取消</el-button>
        <el-button type="primary" :loading="savingCrop" @click="saveCrop">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ChevronLeft, Plus, Pencil, Trash2, MapPin, Wheat, Sprout, ListChecks, Tag
} from 'lucide-vue-next'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getFarm, updateFarm, deleteFarm
} from '@/api/farm'
import {
  listCrops, createCrop, updateCrop, deleteCrop
} from '@/api/crop'
import { pageFarmRecords } from '@/api/record'
import { fmtDate, imgUrl } from '@/utils/format'
import { getRecordStatus } from '@/utils/record'
import EmptyState from '@/components/EmptyState.vue'
import ImageUpload from '@/components/ImageUpload.vue'

const route = useRoute()
const router = useRouter()
const farmId = computed(() => Number(route.params.id))

const farm = ref(null)
const crops = ref([])
const records = ref([])
const loadingCrops = ref(false)

// 农场编辑
const farmDialog = ref(false)
const savingFarm = ref(false)
const farmFormRef = ref(null)
const farmForm = reactive({ name: '', address: '', area: null, description: '' })
const farmRules = {
  name: [
    { required: true, message: '请输入农场名称', trigger: 'blur' },
    { max: 100, message: '最多 100 字符', trigger: 'blur' }
  ]
}

// 作物编辑
const cropDialog = ref(false)
const savingCrop = ref(false)
const cropIsEdit = ref(false)
const cropFormRef = ref(null)
const cropForm = reactive({
  id: null,
  name: '',
  category: '',
  growthCycleDays: null,
  description: '',
  image: ''
})
const cropRules = {
  name: [
    { required: true, message: '请输入作物名称', trigger: 'blur' },
    { max: 100, message: '最多 100 字符', trigger: 'blur' }
  ]
}

const fetchFarm = async () => {
  const { data } = await getFarm(farmId.value)
  farm.value = data
}
const fetchCrops = async () => {
  loadingCrops.value = true
  try {
    const { data } = await listCrops(farmId.value)
    crops.value = data
  } catch (e) {} finally {
    loadingCrops.value = false
  }
}
const fetchRecords = async () => {
  try {
    const { data } = await pageFarmRecords(farmId.value, { page: 1, size: 5 })
    records.value = data.records
  } catch (e) {}
}

const openEdit = () => {
  Object.assign(farmForm, {
    name: farm.value.name,
    address: farm.value.address || '',
    area: farm.value.area,
    description: farm.value.description || ''
  })
  farmDialog.value = true
}

const saveFarm = () => {
  farmFormRef.value.validate(async (valid) => {
    if (!valid) return
    savingFarm.value = true
    try {
      await updateFarm(farmId.value, { ...farmForm })
      ElMessage.success('农场已更新')
      farmDialog.value = false
      fetchFarm()
    } catch (e) {} finally {
      savingFarm.value = false
    }
  })
}

const handleDelete = async () => {
  await ElMessageBox.confirm(`确定删除农场 "${farm.value.name}" ?`, '删除农场', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
  })
  try {
    await deleteFarm(farmId.value)
    ElMessage.success('农场已删除')
    router.push('/farms')
  } catch (e) {}
}

const openCropCreate = () => {
  cropIsEdit.value = false
  Object.assign(cropForm, {
    id: null, name: '', category: '',
    growthCycleDays: null, description: '', image: ''
  })
  cropDialog.value = true
}
const openCropEdit = (c) => {
  cropIsEdit.value = true
  Object.assign(cropForm, {
    id: c.id,
    name: c.name,
    category: c.category || '',
    growthCycleDays: c.growthCycleDays,
    description: c.description || '',
    image: c.image || ''
  })
  cropDialog.value = true
}

const saveCrop = () => {
  cropFormRef.value.validate(async (valid) => {
    if (!valid) return
    savingCrop.value = true
    try {
      const payload = {
        name: cropForm.name,
        category: cropForm.category,
        growthCycleDays: cropForm.growthCycleDays,
        description: cropForm.description,
        image: cropForm.image
      }
      if (cropIsEdit.value) {
        await updateCrop(cropForm.id, payload)
        ElMessage.success('作物已更新')
      } else {
        await createCrop(farmId.value, payload)
        ElMessage.success('作物已添加')
      }
      cropDialog.value = false
      fetchCrops()
    } catch (e) {} finally {
      savingCrop.value = false
    }
  })
}

const handleCropDelete = async (c) => {
  await ElMessageBox.confirm(`确定删除作物 "${c.name}" ?`, '删除作物', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
  })
  try {
    await deleteCrop(c.id)
    ElMessage.success('作物已删除')
    fetchCrops()
  } catch (e) {}
}

onMounted(() => {
  fetchFarm()
  fetchCrops()
  fetchRecords()
})
</script>

<style scoped lang="scss">
.farm-detail { padding-bottom: 32px; }
.back-row { margin-bottom: 16px; }

.head-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  padding: 24px;
  margin-bottom: 32px;
}
.head-left {
  display: flex;
  gap: 20px;
  align-items: flex-start;
}
.thumb {
  width: 80px;
  height: 80px;
  border-radius: var(--agri-radius-md);
  background: linear-gradient(135deg, var(--agri-olive) 0%, var(--agri-olive-dk) 100%);
  color: var(--agri-cream);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
  img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    display: block;
  }
}
.title {
  font-family: var(--agri-font-display);
  font-size: 28px;
  font-weight: 700;
  color: var(--agri-text);
  margin-bottom: 6px;
}
.meta {
  font-size: 13px;
  color: var(--agri-text-muted);
  display: flex;
  align-items: center;
  gap: 6px;
}
.divider { color: var(--agri-mist); }
.desc {
  margin-top: 8px;
  font-size: 13px;
  color: var(--agri-text-soft);
  max-width: 600px;
}

.section { margin-top: 32px; }
.section-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 16px;
}
.section-title {
  font-family: var(--agri-font-display);
  font-size: 20px;
  font-weight: 700;
  color: var(--agri-text);
}
.section-sub {
  font-size: 13px;
  color: var(--agri-text-muted);
  margin-top: 2px;
}

.crop-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 16px;
}
.crop-card {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  overflow: hidden;
  transition: transform .25s, box-shadow .25s;
  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--agri-shadow-md);
  }
}
.crop-img {
  height: 140px;
  background: var(--agri-beige-dk);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--agri-olive);
  overflow: hidden;
  img { width: 100%; height: 100%; object-fit: cover; }
}
.crop-body {
  padding: 16px;
}
.crop-body h4 {
  font-family: var(--agri-font-display);
  font-size: 17px;
  font-weight: 700;
  color: var(--agri-text);
  margin-bottom: 6px;
}
.crop-cat {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: var(--agri-clay);
  margin-bottom: 4px;
}
.crop-cycle {
  font-size: 12px;
  color: var(--agri-text-muted);
  margin-bottom: 6px;
}
.crop-desc {
  font-size: 13px;
  color: var(--agri-text-soft);
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.crop-foot {
  padding: 8px 16px;
  border-top: 1px dashed var(--agri-border);
  display: flex;
  justify-content: flex-end;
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
    &:hover {
      background: var(--agri-beige);
      color: var(--agri-olive-dk);
    }
  }
}

.record-table {
  background: var(--agri-cream);
  border-radius: var(--agri-radius-md);
  overflow: hidden;
}
.status-tag {
  display: inline-block;
  padding: 3px 10px;
  font-size: 11px;
  font-weight: 600;
  border-radius: var(--agri-radius-pill);
  &.status--growing   { background: rgba(107, 122, 79, 0.15); color: var(--agri-olive-dk); }
  &.status--harvested { background: rgba(184, 85, 61, 0.15);  color: var(--agri-clay-dk); }
  &.status--pending   { background: rgba(120, 113, 108, 0.15); color: #78716c; }
}
</style>
