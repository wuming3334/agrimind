<template>
  <div class="record-list">
    <div class="head-row">
      <div>
        <span class="agri-eyebrow">
          <ListChecks :size="14" /> 种植记录
        </span>
        <h1 class="agri-page-title">种植记录</h1>
        <p class="agri-page-subtitle">所有农场的种植条目,按时间倒序排列</p>
      </div>
      <div class="head-actions">
        <el-input
          v-model="filter.keyword"
          placeholder="搜索作物/农场/备注"
          clearable
          style="width: 240px"
          @input="onKeywordInput"
        >
          <template #prefix><Search :size="14" /></template>
        </el-input>
        <el-button
          type="danger"
          :icon="Trash2"
          :disabled="!selectedIds.length"
          @click="handleBatchDelete"
        >批量删除 ({{ selectedIds.length }})</el-button>
        <el-button type="primary" @click="$router.push('/farm/records/new')">
          <Plus :size="14" style="margin-right:4px" /> 新增记录
        </el-button>
      </div>
    </div>

    <div class="filter-bar">
      <el-select
        v-model="filter.farmId"
        placeholder="按农场筛选"
        clearable
        style="width: 200px"
        @change="onFarmChange"
      >
        <el-option v-for="f in farms" :key="f.id" :label="f.name" :value="f.id" />
      </el-select>
      <el-select
        v-model="filter.cropId"
        placeholder="按作物筛选"
        clearable
        :disabled="!filter.farmId"
        style="width: 180px"
        @change="onFilterChange"
      >
        <el-option
          v-for="c in crops"
          :key="c.id"
          :label="c.name"
          :value="c.id"
        />
      </el-select>
      <el-select
        v-model="filter.status"
        placeholder="采收状态"
        clearable
        style="width: 140px"
        @change="onFilterChange"
      >
        <el-option label="全部" value="all" />
        <el-option label="待种植" value="pending" />
        <el-option label="生长中" value="growing" />
        <el-option label="已采收" value="harvested" />
      </el-select>
      <el-date-picker
        v-model="filter.dateRange"
        type="daterange"
        range-separator="至"
        start-placeholder="种植起始"
        end-placeholder="种植截止"
        value-format="YYYY-MM-DD"
        style="width: 280px"
        @change="onFilterChange"
      />
      <el-button @click="resetFilter">
        <RotateCcw :size="14" style="margin-right:4px" /> 重置
      </el-button>
    </div>

    <div v-loading="loading">
      <el-table
        v-if="records.length"
        :data="records"
        stripe
        class="table"
        :row-key="row => row.id"
        @selection-change="rows => selectedIds = rows.map(r => r.id)"
      >
        <el-table-column type="selection" width="48" />
        <el-table-column label="农场" min-width="140">
          <template #default="{ row }">
            <router-link
              v-if="row.farmId"
              :to="`/farm/detail/${row.farmId}`"
              class="farm-cell"
            >
              {{ row.farmName || `农场#${row.farmId}` }}
            </router-link>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="cropName" label="作物" width="120" />
        <el-table-column label="种植时间" width="120">
          <template #default="{ row }">{{ fmtDate(row.plantingDate) }}</template>
        </el-table-column>
        <el-table-column label="面积(亩)" width="100">
          <template #default="{ row }">{{ row.plantingArea ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="预期产量(kg)" width="120">
          <template #default="{ row }">{{ row.expectedYield ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="实际产量(kg)" width="120">
          <template #default="{ row }">
            <span v-if="row.actualYield" class="yield-cell">{{ row.actualYield }}</span>
            <span v-else class="yield-empty">待录入</span>
          </template>
        </el-table-column>
        <el-table-column label="采收状态" width="100">
          <template #default="{ row }">
            <span class="status-tag" :class="`status--${getRecordStatus(row).key}`">
              {{ getRecordStatus(row).label }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="照片" width="80">
          <template #default="{ row }">
            <div v-if="row.images" class="thumb-cell">
              <img :src="imgUrl(row.images.split(',')[0])" alt="">
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="notes" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <div class="op-cell">
              <el-button text @click="$router.push(`/farm/records/${row.id}/edit`)">
                <Pencil :size="12" /> 编辑
              </el-button>
              <el-button text type="danger" @click="handleDelete(row)">
                <Trash2 :size="12" /> 删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <EmptyState
        v-else-if="!loading"
        :icon="ListChecks"
        title="还没有种植记录"
        desc="新增第一条记录,开始追踪每块地的种植与产出"
      >
        <el-button type="primary" @click="$router.push('/farm/records/new')">
          <Plus :size="14" style="margin-right:4px" /> 新增记录
        </el-button>
      </EmptyState>
    </div>

    <div v-if="total > 0" class="pagination">
      <el-pagination
        v-model:current-page="filter.page"
        v-model:page-size="filter.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @current-change="fetchList"
        @size-change="fetchList"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Plus, Pencil, Trash2, ListChecks, Search, RotateCcw } from 'lucide-vue-next'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pageRecords, deleteRecord, batchDeleteRecords } from '@/api/record'
import { listFarms } from '@/api/farm'
import { listCrops } from '@/api/crop'
import { fmtDate, imgUrl } from '@/utils/format'
import { getRecordStatus } from '@/utils/record'
import EmptyState from '@/components/EmptyState.vue'

const records = ref([])
const total = ref(0)
const loading = ref(false)
const farms = ref([])
const crops = ref([])
const selectedIds = ref([])

const filter = reactive({
  farmId: null,
  cropId: null,
  status: 'all',
  dateRange: [],
  keyword: '',
  page: 1,
  size: 10
})

let searchTimer = null
const onKeywordInput = () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    filter.page = 1
    fetchList()
  }, 300)
}

const onFilterChange = () => {
  filter.page = 1
  fetchList()
}

const onFarmChange = async () => {
  // 切农场时清空作物筛选
  filter.cropId = null
  filter.page = 1
  crops.value = []
  if (filter.farmId) {
    try {
      const { data } = await listCrops(filter.farmId)
      crops.value = data || []
    } catch (e) {
      crops.value = []
    }
  }
  fetchList()
}

const resetFilter = () => {
  filter.farmId = null
  filter.cropId = null
  filter.status = 'all'
  filter.dateRange = []
  filter.keyword = ''
  filter.page = 1
  crops.value = []
  fetchList()
}

const fetchList = async () => {
  loading.value = true
  try {
    const [startDate, endDate] = filter.dateRange || []
    const { data } = await pageRecords({
      farmId: filter.farmId || undefined,
      cropId: filter.cropId || undefined,
      keyword: filter.keyword || undefined,
      status: filter.status === 'all' ? undefined : filter.status,
      startDate: startDate || undefined,
      endDate: endDate || undefined,
      page: filter.page,
      size: filter.size
    })
    records.value = data.records
    total.value = Number(data.total)
  } catch (e) {} finally {
    loading.value = false
  }
}

const handleDelete = async (row) => {
  await ElMessageBox.confirm(`确定删除这条 ${row.cropName} 的记录?`, '删除确认', {
    type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
  })
  try {
    await deleteRecord(row.id)
    ElMessage.success('记录已删除')
    fetchList()
  } catch (e) {}
}

const handleBatchDelete = async () => {
  if (!selectedIds.value.length) return
  await ElMessageBox.confirm(
    `确认批量删除选中的 ${selectedIds.value.length} 条种植记录?`,
    '批量删除种植记录',
    { type: 'error', confirmButtonText: '批量删除', cancelButtonText: '取消' }
  )
  try {
    const { data } = await batchDeleteRecords(selectedIds.value)
    const failedCount = data.failed?.length || 0
    ElMessage.success(`删除完成,成功 ${data.success} 条${failedCount ? `,跳过 ${failedCount} 条` : ''}`)
    if (failedCount) console.warn('批量删除种植记录跳过项:', data.failed)
    selectedIds.value = []
    await fetchList()
  } catch (e) {
    /* 用户取消或网络错 */
  }
}

onMounted(async () => {
  try {
    const { data } = await listFarms()
    farms.value = data
  } catch (e) {}
  fetchList()
})
</script>

<style scoped lang="scss">
.record-list { padding-bottom: 32px; }
.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 24px;
}
.head-actions {
  display: flex;
  gap: 12px;
  align-items: center;
}
.filter-bar {
  margin-bottom: 16px;
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  align-items: center;
}
.table {
  background: var(--agri-cream);
  border-radius: var(--agri-radius-md);
  overflow: hidden;
}
.yield-cell {
  color: var(--agri-olive-dk);
  font-weight: 600;
}
.farm-cell {
  color: var(--agri-olive-dk);
  font-weight: 600;
  text-decoration: none;
  &:hover { text-decoration: underline; }
}
.text-muted {
  color: var(--agri-stone);
  font-size: 12px;
}
.yield-empty {
  color: var(--agri-stone);
  font-size: 12px;
}
.status-tag {
  display: inline-block;
  padding: 3px 10px;
  font-size: 11px;
  font-weight: 600;
  border-radius: var(--agri-radius-pill);
  &.status--growing   { background: rgba(107, 122, 79, 0.15); color: var(--agri-olive-dk); }
  &.status--harvested { background: rgba(184, 85, 61, 0.15);  color: var(--agri-clay-dk); }
  &.status--pending   { background: rgba(120, 113, 98, 0.15); color: #78716c; }
}
.thumb-cell {
  width: 40px;
  height: 40px;
  border-radius: var(--agri-radius-xs);
  overflow: hidden;
  img { width: 100%; height: 100%; object-fit: cover; }
}
.op-cell {
  display: flex;
  align-items: center;
  gap: 4px;
}
.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}
</style>
