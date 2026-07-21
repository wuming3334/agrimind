<template>
  <div class="record-form">
    <div class="back-row">
      <el-button text @click="goBack">
        <ChevronLeft :size="16" style="margin-right:4px" /> 返回
      </el-button>
    </div>

    <div class="form-card agri-fade-in">
      <span class="agri-eyebrow">
        <ListChecks :size="14" /> {{ isEdit ? '编辑种植记录' : '新增种植记录' }}
      </span>
      <h1 class="agri-page-title">{{ isEdit ? '编辑这条记录' : '记录一次种植' }}</h1>
      <p class="agri-page-subtitle">把每次播种/采收写下来,积累成你的农场数据</p>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        class="form-grid"
      >
        <div class="form-col">
          <el-form-item label="农场" prop="farmId">
            <el-select
              v-model="form.farmId"
              placeholder="选择农场"
              style="width:100%"
              @change="onFarmChange"
            >
              <el-option
                v-for="f in farms"
                :key="f.id"
                :label="f.name"
                :value="f.id"
              />
            </el-select>
          </el-form-item>

          <el-form-item label="作物" prop="cropId">
            <el-select
              v-model="form.cropId"
              placeholder="先选农场,再选作物"
              style="width:100%"
              :disabled="!form.farmId"
            >
              <el-option
                v-for="c in crops"
                :key="c.id"
                :label="c.name"
                :value="c.id"
              />
            </el-select>
          </el-form-item>

          <el-form-item label="种植时间" prop="plantingDate">
            <el-date-picker
              v-model="form.plantingDate"
              type="datetime"
              placeholder="选择种植时间"
              format="YYYY-MM-DD HH:mm"
              value-format="YYYY-MM-DDTHH:mm:ss"
              style="width:100%"
            />
          </el-form-item>
        </div>

        <div class="form-col">
          <el-form-item label="种植面积(亩)">
            <el-input-number v-model="form.plantingArea" :min="0" :precision="2" controls-position="right" style="width:100%" />
          </el-form-item>

          <el-form-item label="预期产量(kg)">
            <el-input-number v-model="form.expectedYield" :min="0" :precision="2" controls-position="right" style="width:100%" />
          </el-form-item>

          <el-form-item label="实际产量(kg)">
            <el-input-number v-model="form.actualYield" :min="0" :precision="2" controls-position="right" style="width:100%" />
          </el-form-item>
        </div>

        <div class="form-col form-col--full">
          <el-form-item label="现场照片(最多 6 张)">
            <ImageUpload v-model="form.images" :limit="6" />
          </el-form-item>

          <el-form-item label="备注">
            <el-input
              v-model="form.notes"
              type="textarea"
              :rows="4"
              placeholder="记录土壤情况、用药、灌溉等信息"
              maxlength="500"
              show-word-limit
            />
          </el-form-item>
        </div>
      </el-form>

      <div class="form-actions">
        <el-button @click="goBack">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">
          {{ isEdit ? '保存修改' : '创建记录' }}
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronLeft, ListChecks } from 'lucide-vue-next'
import { ElMessage } from 'element-plus'
import { listFarms } from '@/api/farm'
import { listCrops } from '@/api/crop'
import {
  createRecord, updateRecord, getRecord
} from '@/api/record'
import ImageUpload from '@/components/ImageUpload.vue'

const route = useRoute()
const router = useRouter()

const isEdit = computed(() => !!route.params.id)
const formRef = ref(null)
const saving = ref(false)
const farms = ref([])
const crops = ref([])

const form = reactive({
  id: null,
  farmId: null,
  cropId: null,
  plantingDate: '',
  plantingArea: null,
  expectedYield: null,
  actualYield: null,
  images: [],
  notes: ''
})

const rules = {
  farmId: [{ required: true, message: '请选择农场', trigger: 'change' }],
  cropId: [{ required: true, message: '请选择作物', trigger: 'change' }],
  plantingDate: [{ required: true, message: '请选择种植时间', trigger: 'change' }]
}

const onFarmChange = async () => {
  form.cropId = null
  if (!form.farmId) {
    crops.value = []
    return
  }
  try {
    const { data } = await listCrops(form.farmId)
    crops.value = data
  } catch (e) {}
}

const handleSave = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = {
        cropId: form.cropId,
        plantingDate: form.plantingDate,
        plantingArea: form.plantingArea,
        expectedYield: form.expectedYield,
        actualYield: form.actualYield,
        images: Array.isArray(form.images) ? form.images.join(',') : form.images,
        notes: form.notes
      }
      if (isEdit.value) {
        await updateRecord(form.id, payload)
        ElMessage.success('记录已更新')
      } else {
        await createRecord(form.farmId, payload)
        ElMessage.success('记录已创建')
      }
      router.push('/farm/records')
    } catch (e) {} finally {
      saving.value = false
    }
  })
}

const goBack = () => router.back()

onMounted(async () => {
  try {
    const { data } = await listFarms()
    farms.value = data
  } catch (e) {}

  // 新建时从 query 取 farmId
  if (route.query.farmId) {
    form.farmId = Number(route.query.farmId)
    await onFarmChange()
  }

  if (isEdit.value) {
    const { data } = await getRecord(route.params.id)
    form.id = data.id
    form.farmId = data.farmId
    form.cropId = data.cropId
    form.plantingDate = data.plantingDate
    form.plantingArea = data.plantingArea
    form.expectedYield = data.expectedYield
    form.actualYield = data.actualYield
    form.images = data.images ? data.images.split(',').filter(Boolean) : []
    form.notes = data.notes || ''
    // 加载该农场下的作物
    await onFarmChange()
  }
})
</script>

<style scoped lang="scss">
.record-form { padding-bottom: 32px; max-width: 920px; }
.back-row { margin-bottom: 16px; }
.form-card {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  padding: 32px;
}
.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 24px;
  margin-top: 16px;
}
@media (max-width: 760px) {
  .form-grid { grid-template-columns: 1fr; }
}
.form-col {
  display: flex;
  flex-direction: column;
  &--full { grid-column: 1 / -1; margin-top: 8px; }
}
.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  margin-top: 24px;
  padding-top: 20px;
  border-top: 1px dashed var(--agri-border);
}
</style>
