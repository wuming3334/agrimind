<template>
  <div class="log-list">
    <!-- 过滤区 -->
    <el-form :inline="true" :model="filter" class="filter-bar">
      <el-form-item label="模块">
        <el-select v-model="filter.module" placeholder="全部" clearable style="width:140px">
          <el-option v-for="m in modules" :key="m" :label="m" :value="m" />
        </el-select>
      </el-form-item>
      <el-form-item label="用户名">
        <el-input v-model="filter.username" placeholder="模糊匹配" clearable style="width:140px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="filter.status" placeholder="全部" clearable style="width:120px">
          <el-option label="成功" :value="1" />
          <el-option label="失败" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item label="时间">
        <el-date-picker
          v-model="timeRange"
          type="datetimerange"
          range-separator="至"
          start-placeholder="开始"
          end-placeholder="结束"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width:380px"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :icon="Search" @click="onQuery">查询</el-button>
        <el-button :icon="Refresh" @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 顶部操作栏 -->
    <div class="action-bar">
      <el-button
        v-if="userStore.isAdmin"
        type="primary"
        :icon="Download"
        :loading="exporting"
        @click="handleExport"
      >导出 Excel</el-button>
      <el-upload
        v-if="userStore.isSuperAdmin"
        :show-file-list="false"
        :http-request="handleImport"
        :before-upload="beforeImport"
        accept=".xlsx"
      >
        <el-button type="warning" :icon="Upload" :loading="importing">导入 Excel</el-button>
      </el-upload>
      <el-button
        v-if="userStore.isSuperAdmin"
        type="danger"
        :icon="Trash2"
        :disabled="!selectedIds.length"
        @click="handleBatchDelete"
      >批量删除(归档) ({{ selectedIds.length }})</el-button>
      <span class="action-hint">已选 {{ selectedIds.length }} 条</span>
    </div>

    <!-- 表格 -->
    <el-table
      :data="list"
      v-loading="loading"
      border
      stripe
      size="small"
      max-height="600"
      @selection-change="onSelectionChange"
    >
      <el-table-column
        v-if="userStore.isSuperAdmin"
        type="selection"
        width="48"
      />
      <el-table-column prop="createTime" label="时间" width="160" />
      <el-table-column prop="username" label="用户" width="120">
        <template #default="{ row }">
          <span :class="row.role === 'super_admin' ? 'role-admin' : (row.role === 'admin' ? 'role-operator' : 'role-user')">
            {{ row.username || '-' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="role" label="角色" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.role === 'super_admin'" type="warning" size="small">超管</el-tag>
          <el-tag v-else-if="row.role === 'admin'" type="success" size="small">管理员</el-tag>
          <el-tag v-else-if="row.role === 'user'" type="info" size="small">普通</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column prop="module" label="模块" width="90" />
      <el-table-column prop="action" label="操作" width="130" />
      <el-table-column prop="method" label="方法" width="80" />
      <el-table-column prop="url" label="URL" min-width="200">
        <template #default="{ row }">
          <el-tooltip :content="row.url" placement="top">
            <span class="cell-ellipsis">{{ row.url }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column prop="ip" label="IP" width="120" />
      <el-table-column prop="duration" label="耗时" width="80">
        <template #default="{ row }">{{ row.duration }}ms</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="80">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
            {{ row.status === 1 ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="错误信息" min-width="200">
        <template #default="{ row }">
          <el-popover
            v-if="row.errorMsg"
            placement="left"
            :width="500"
            trigger="click"
            :content="row.errorMsg"
          >
            <template #reference>
              <span class="cell-ellipsis error-msg">{{ row.errorMsg }}</span>
            </template>
          </el-popover>
          <span v-else>-</span>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页 -->
    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="filter.pageNum"
        v-model:page-size="filter.pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :total="total"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @size-change="onQuery"
        @current-change="onQuery"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Search, Refresh, Download, Upload } from '@element-plus/icons-vue'
import { Trash2 } from 'lucide-vue-next'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import {
  getLogList, getLogModules,
  exportLogs, importLogs, batchDeleteLogs
} from '@/api/admin'

const userStore = useUserStore()

const filter = reactive({
  pageNum: 1,
  pageSize: 20,
  module: '',
  username: '',
  status: null,
  startTime: '',
  endTime: ''
})
const timeRange = ref([])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const modules = ref([])

const selectedIds = ref([])
const exporting = ref(false)
const importing = ref(false)

const onSelectionChange = (rows) => {
  selectedIds.value = rows.map(r => r.id)
}

const buildParams = () => {
  const p = {
    pageNum: filter.pageNum,
    pageSize: filter.pageSize
  }
  if (filter.module) p.module = filter.module
  if (filter.username) p.username = filter.username
  if (filter.status != null && filter.status !== '') p.status = filter.status
  if (timeRange.value && timeRange.value.length === 2) {
    p.startTime = timeRange.value[0]
    p.endTime = timeRange.value[1]
  }
  return p
}

const fetchList = async () => {
  loading.value = true
  try {
    const { data } = await getLogList(buildParams())
    list.value = data.records || []
    total.value = data.total || 0
  } catch (e) {
    ElMessage.error('加载日志失败')
  } finally {
    loading.value = false
  }
}

const fetchModules = async () => {
  try {
    const { data } = await getLogModules()
    modules.value = data || []
  } catch (_) {
    modules.value = []
  }
}

const onQuery = () => {
  filter.pageNum = 1
  fetchList()
}

const onReset = () => {
  filter.module = ''
  filter.username = ''
  filter.status = null
  filter.startTime = ''
  filter.endTime = ''
  timeRange.value = []
  filter.pageNum = 1
  fetchList()
}

const handleExport = async () => {
  exporting.value = true
  try {
    const res = await exportLogs(buildParams())
    const blob = new Blob([res.data], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
    })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `operation_log_${Date.now()}.xlsx`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败')
  } finally {
    exporting.value = false
  }
}

const beforeImport = (file) => {
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('文件大小不能超过 5MB')
    return false
  }
  if (!file.name.toLowerCase().endsWith('.xlsx')) {
    ElMessage.error('仅支持 .xlsx 文件')
    return false
  }
  return true
}

const handleImport = async ({ file }) => {
  importing.value = true
  try {
    const { data } = await importLogs(file)
    const failedCount = data.failed?.length || 0
    ElMessage.success(
      `导入完成:总 ${data.total} 行,新增 ${data.inserted} 条,更新 ${data.updated} 条${failedCount ? `,失败 ${failedCount} 行` : ''}`
    )
    if (failedCount) console.warn('导入失败明细:', data.failed)
    await fetchList()
  } catch (e) {
    // 错误已被 request.js 拦截器处理
  } finally {
    importing.value = false
  }
}

const handleBatchDelete = async () => {
  if (!selectedIds.value.length) return
  await ElMessageBox.confirm(
    `确认归档删除选中的 ${selectedIds.value.length} 条日志?\n\n删除前会写入 operation_log_archive 表,可在归档表中恢复(配合 Excel 导出/导入)。`,
    '批量归档删除',
    {
      type: 'warning',
      confirmButtonText: '归档并删除',
      cancelButtonText: '取消',
      dangerouslyUseHTMLString: false
    }
  )
  try {
    const { data } = await batchDeleteLogs(selectedIds.value)
    const failedCount = data.failed?.length || 0
    ElMessage.success(
      `归档删除完成:成功 ${data.success} 条${failedCount ? `,跳过 ${failedCount} 条` : ''}`
    )
    if (failedCount) console.warn('批量归档删除跳过项:', data.failed)
    selectedIds.value = []
    await fetchList()
  } catch (e) {}
}

onMounted(() => {
  fetchModules()
  fetchList()
})
</script>

<style lang="scss" scoped>
.log-list {
  padding: 12px 0;
}
.filter-bar {
  margin-bottom: 12px;
}
.action-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  padding: 10px 14px;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
}
.action-hint {
  margin-left: auto;
  font-size: 12px;
  color: var(--agri-text-muted);
}
.cell-ellipsis {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
}
.error-msg {
  color: #f56c6c;
  cursor: pointer;
  max-width: 240px;
}
.role-admin {
  color: #e6a23c;
  font-weight: 600;
}
.role-operator {
  color: #67c23a;
  font-weight: 600;
}
.role-user {
  color: #409eff;
}
.pagination-bar {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
