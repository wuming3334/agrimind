<template>
  <div class="admin-panel">
    <div class="head-row">
      <div>
        <span class="agri-eyebrow">
          <ShieldCheck :size="14" />
          {{ userStore.isSuperAdmin ? '超级管理员' : '管理员' }}
        </span>
        <h1 class="agri-page-title">管理后台</h1>
        <p class="agri-page-subtitle">系统用户、农场与种植记录的全局视图</p>
      </div>
      <el-button :icon="RefreshCw" @click="reloadAll" :loading="loading">
        刷新数据
      </el-button>
    </div>

    <el-tabs v-model="activeTab" class="agri-tabs" @tab-change="onTabChange">
      <!-- ============ 用户管理 ============ -->
      <el-tab-pane name="users">
        <template #label>
          <span class="tab-label">
            <Users :size="14" /> 用户管理
            <span class="tab-count">{{ totalUsers }}</span>
          </span>
        </template>

        <div v-loading="loadingUsers">
          <div class="stat-row">
            <div class="stat-card">
              <Users :size="20" />
              <div>
                <div class="stat-num">{{ totalUsers }}</div>
                <div class="stat-label">注册用户</div>
              </div>
            </div>
            <div class="stat-card">
              <Crown :size="20" />
              <div>
                <div class="stat-num">{{ superAdminCount }}</div>
                <div class="stat-label">超级管理员</div>
              </div>
            </div>
            <div class="stat-card">
              <ShieldCheck :size="20" />
              <div>
                <div class="stat-num">{{ adminCount }}</div>
                <div class="stat-label">运营管理员</div>
              </div>
            </div>
            <div class="stat-card">
              <UserCircle :size="20" />
              <div>
                <div class="stat-num">{{ normalUserCount }}</div>
                <div class="stat-label">普通用户</div>
              </div>
            </div>
          </div>

          <el-form :inline="true" :model="userFilter" class="filter-bar filter-bar--records">
            <el-form-item label="关键字">
              <el-input
                v-model="userFilter.keyword"
                placeholder="按 UID / 用户名 / 昵称 搜索"
                clearable
                :prefix-icon="Search"
                style="width: 180px"
                @keyup.enter="onQueryUsers"
              />
            </el-form-item>
            <el-form-item label="角色">
              <el-select
                v-model="userFilter.role"
                placeholder="全部"
                clearable
                style="width: 140px"
                @change="onQueryUsers"
              >
                <el-option label="超级管理员" value="super_admin" />
                <el-option label="运营管理员" value="admin" />
                <el-option label="普通用户" value="user" />
              </el-select>
            </el-form-item>
            <el-form-item label="注册时间">
              <el-date-picker
                v-model="userTimeRange"
                type="datetimerange"
                range-separator="至"
                start-placeholder="开始"
                end-placeholder="结束"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 300px"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="onQueryUsers">查询</el-button>
              <el-button :icon="RefreshCw" @click="onResetUsers">重置</el-button>
            </el-form-item>
          </el-form>

          <div v-if="userStore.isSuperAdmin" class="action-bar">
            <el-button
              type="danger"
              :icon="Trash2"
              :disabled="!selectedUserIds.length"
              @click="handleBatchDeleteUsers"
            >批量删除 ({{ selectedUserIds.length }})</el-button>
            <span class="action-hint">已选 {{ selectedUserIds.length }} 条</span>
          </div>

          <div class="table-wrap">
            <el-table
              :data="users"
              @selection-change="onUserSelectionChange"
              v-loading="loadingUsers"
              border
              stripe
              size="small"
            >
              <el-table-column
                v-if="userStore.isSuperAdmin"
                type="selection"
                width="48"
                :selectable="(row) => row.id !== currentUserId && row.role !== 'super_admin'"
              />
              <el-table-column prop="id" label="ID" width="70" />
              <el-table-column label="用户" min-width="200">
                <template #default="{ row }">
                  <div class="user-cell">
                    <img v-if="row.avatar" :src="row.avatar" class="user-avatar" />
                    <div v-else class="user-avatar placeholder">
                      <UserCircle :size="16" />
                    </div>
                    <span>{{ row.username }}</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="nickname" label="昵称" min-width="120">
                <template #default="{ row }">{{ row.nickname || '-' }}</template>
              </el-table-column>
              <el-table-column prop="phone" label="联系方式" min-width="120">
                <template #default="{ row }">{{ row.phone || '-' }}</template>
              </el-table-column>
              <el-table-column label="角色" width="130">
                <template #default="{ row }">
                  <span
                    class="role-tag"
                    :class="row.role === 'super_admin' ? 'role-tag--super' : (row.role === 'admin' ? 'role-tag--admin' : 'role-tag--user')"
                  >
                    <Crown v-if="row.role === 'super_admin'" :size="11" />
                    <ShieldCheck v-else-if="row.role === 'admin'" :size="11" />
                    {{ roleLabel(row.role) }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column prop="createTime" label="注册时间" width="170">
                <template #default="{ row }">{{ fmtDate(row.createTime) }}</template>
              </el-table-column>
              <el-table-column label="操作" min-width="280" fixed="right">
                <template #default="{ row }">
                  <div class="row-actions">
                    <template v-if="userStore.isSuperAdmin">
                      <el-dropdown @command="(r) => handleRoleChange(row, r)">
                        <button class="btn-text btn-text--primary">
                          <Crown :size="13" /> 角色
                        </button>
                        <template #dropdown>
                          <el-dropdown-menu>
                            <el-dropdown-item
                              command="super_admin"
                              :disabled="row.role === 'super_admin'"
                            >设为超级管理员</el-dropdown-item>
                            <el-dropdown-item
                              command="admin"
                              :disabled="row.role === 'admin'"
                            >设为运营管理员</el-dropdown-item>
                            <el-dropdown-item
                              command="user"
                              :disabled="row.role === 'user' || (row.role === 'super_admin' && superAdminCount <= 1) || row.id === currentUserId"
                            >降为普通用户</el-dropdown-item>
                          </el-dropdown-menu>
                        </template>
                      </el-dropdown>
                    </template>
                    <button
                      class="btn-text btn-text--info"
                      :disabled="row.role === 'super_admin'"
                      :title="row.role === 'super_admin' ? '不能重置超级管理员密码' : '重置为默认密码 123456'"
                      @click="handleResetPassword(row)"
                    >
                      <KeyRound :size="13" /> 重置密码
                    </button>
                    <button
                      v-if="userStore.isSuperAdmin"
                      class="btn-text btn-text--danger"
                      :disabled="row.id === currentUserId || row.role === 'super_admin'"
                      :title="row.id === currentUserId ? '不能删除自己' : (row.role === 'super_admin' ? '不能删除超级管理员' : '')"
                      @click="handleDeleteUser(row)"
                    >
                      <Trash2 :size="13" /> 删除
                    </button>
                  </div>
                </template>
              </el-table-column>
            </el-table>
            <div v-if="!users.length && !loadingUsers" class="empty-cell">
              暂无用户数据
            </div>
            <div v-if="users.length || totalUsers > 0" class="pagination-bar">
              <span class="pagination-bar__info">
                当前显示第 {{ (userFilter.pageNum - 1) * userFilter.pageSize + 1 }} - {{ Math.min(userFilter.pageNum * userFilter.pageSize, totalUsers) }} 条 / 共 {{ totalUsers }} 条
              </span>
              <el-pagination
                v-model:current-page="userFilter.pageNum"
                v-model:page-size="userFilter.pageSize"
                :page-sizes="[10, 20, 50, 100]"
                :total="totalUsers"
                layout="sizes, prev, pager, next, jumper"
                background
                @size-change="onQueryUsers"
                @current-change="onQueryUsers"
              />
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- ============ 农场总览 ============ -->
      <el-tab-pane name="farms">
        <template #label>
          <span class="tab-label">
            <Wheat :size="14" /> 农场总览
            <span class="tab-count">{{ farms.length }}</span>
          </span>
        </template>

        <div v-loading="loadingFarms">
          <div class="stat-row">
            <div class="stat-card">
              <Wheat :size="20" />
              <div>
                <div class="stat-num">{{ farms.length }}</div>
                <div class="stat-label">农场总数</div>
              </div>
            </div>
            <div class="stat-card">
              <Maximize :size="20" />
              <div>
                <div class="stat-num">{{ totalArea.toFixed(1) }}</div>
                <div class="stat-label">总面积(亩)</div>
              </div>
            </div>
            <div class="stat-card">
              <Sprout :size="20" />
              <div>
                <div class="stat-num">{{ uniqueOwners }}</div>
                <div class="stat-label">农场主数量</div>
              </div>
            </div>
          </div>

          <el-form v-if="userStore.isAdmin" :inline="true" :model="farmFilter" class="filter-bar filter-bar--records">
            <el-form-item label="关键字">
              <el-input
                v-model="farmFilter.keyword"
                placeholder="按名称/地址搜索"
                clearable
                :prefix-icon="Search"
                style="width: 180px"
                @keyup.enter="onQueryFarms"
              />
            </el-form-item>
            <el-form-item label="所属用户ID">
              <el-input
                v-model.number="farmFilter.userId"
                placeholder="用户ID"
                clearable
                style="width: 120px"
              />
            </el-form-item>
            <el-form-item label="面积范围(亩)">
              <div class="range-input">
                <el-input
                  v-model.number="farmFilter.minArea"
                  placeholder="最小"
                  clearable
                  style="width: 100px"
                />
                <span class="range-sep">~</span>
                <el-input
                  v-model.number="farmFilter.maxArea"
                  placeholder="最大"
                  clearable
                  style="width: 100px"
                />
              </div>
            </el-form-item>
            <el-form-item label="创建时间">
              <el-date-picker
                v-model="farmTimeRange"
                type="datetimerange"
                range-separator="至"
                start-placeholder="开始"
                end-placeholder="结束"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 300px"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="onQueryFarms">查询</el-button>
              <el-button :icon="RefreshCw" @click="onResetFarms">重置</el-button>
            </el-form-item>
          </el-form>

          <div v-if="userStore.isAdmin" class="action-bar">
            <el-button
              type="danger"
              :icon="Trash2"
              :disabled="!selectedFarmIds.length"
              @click="handleBatchDeleteFarms"
            >批量删除 ({{ selectedFarmIds.length }})</el-button>
            <span class="action-hint">已选 {{ selectedFarmIds.length }} 条</span>
          </div>

          <div class="table-wrap">
            <el-table
              :data="farms"
              @selection-change="onFarmSelectionChange"
              border
              stripe
              size="small"
            >
              <el-table-column
                v-if="userStore.isAdmin"
                type="selection"
                width="48"
              />
              <el-table-column prop="id" label="ID" width="70" />
              <el-table-column label="农场名称" min-width="160">
                <template #default="{ row }">
                  <router-link :to="`/farm/detail/${row.id}`" class="link-cell">
                    <Wheat :size="13" /> {{ row.name }}
                  </router-link>
                </template>
              </el-table-column>
              <el-table-column label="所属用户ID" width="120">
                <template #default="{ row }">
                  <span class="user-id-tag">UID: {{ row.userId }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="address" label="地址" min-width="160">
                <template #default="{ row }">{{ row.address || '-' }}</template>
              </el-table-column>
              <el-table-column label="面积(亩)" width="100">
                <template #default="{ row }">{{ row.area != null ? row.area : '-' }}</template>
              </el-table-column>
              <el-table-column label="创建时间" width="170">
                <template #default="{ row }">{{ fmtDate(row.createTime) }}</template>
              </el-table-column>
              <el-table-column v-if="userStore.isAdmin" label="操作" width="110" fixed="right">
                <template #default="{ row }">
                  <div class="row-actions">
                    <button
                      class="btn-text btn-text--danger"
                      :title="'删除该农场(若有关联作物/记录将自动跳过)'"
                      @click="handleDeleteFarm(row)"
                    >
                      <Trash2 :size="13" /> 删除
                    </button>
                  </div>
                </template>
              </el-table-column>
            </el-table>
            <div v-if="!farms.length && !loadingFarms" class="empty-cell">暂无农场数据</div>
            <div v-if="farms.length || totalFarms > 0" class="pagination-bar">
              <span class="pagination-bar__info">
                当前显示第 {{ (farmFilter.pageNum - 1) * farmFilter.pageSize + 1 }} - {{ Math.min(farmFilter.pageNum * farmFilter.pageSize, totalFarms) }} 条 / 共 {{ totalFarms }} 条
              </span>
              <el-pagination
                v-model:current-page="farmFilter.pageNum"
                v-model:page-size="farmFilter.pageSize"
                :page-sizes="[10, 20, 50, 100]"
                :total="totalFarms"
                layout="sizes, prev, pager, next, jumper"
                background
                @size-change="onQueryFarms"
                @current-change="onQueryFarms"
              />
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- ============ 种植记录总览 ============ -->
      <el-tab-pane name="records">
        <template #label>
          <span class="tab-label">
            <ListChecks :size="14" /> 种植记录
            <span class="tab-count">{{ totalRecords }}</span>
          </span>
        </template>

        <div v-loading="loadingRecords">
          <div class="stat-row">
            <div class="stat-card">
              <ListChecks :size="20" />
              <div>
                <div class="stat-num">{{ totalRecords }}</div>
                <div class="stat-label">记录总数</div>
              </div>
            </div>
            <div class="stat-card">
              <TrendingUp :size="20" />
              <div>
                <div class="stat-num">{{ totalYield.toFixed(0) }}</div>
                <div class="stat-label">总产量(kg)</div>
              </div>
            </div>
            <div class="stat-card">
              <Sprout :size="20" />
              <div>
                <div class="stat-num">{{ harvestedCount }}</div>
                <div class="stat-label">已采收记录</div>
              </div>
            </div>
          </div>

          <el-form v-if="userStore.isAdmin" :inline="true" :model="recordFilter" class="filter-bar filter-bar--records">
            <el-form-item label="关键字">
              <el-input
                v-model="recordFilter.keyword"
                placeholder="按备注关键字搜索"
                clearable
                :prefix-icon="Search"
                style="width: 160px"
                @keyup.enter="onQueryRecords"
              />
            </el-form-item>
            <el-form-item label="农场ID">
              <el-input
                v-model.number="recordFilter.farmId"
                placeholder="农场ID"
                clearable
                style="width: 90px"
              />
            </el-form-item>
            <el-form-item label="作物ID">
              <el-input
                v-model.number="recordFilter.cropId"
                placeholder="作物ID"
                clearable
                style="width: 90px"
              />
            </el-form-item>
            <el-form-item label="种植面积(亩)">
              <div class="range-input">
                <el-input
                  v-model.number="recordFilter.minPlantingArea"
                  placeholder="最小"
                  clearable
                  style="width: 80px"
                />
                <span class="range-sep">~</span>
                <el-input
                  v-model.number="recordFilter.maxPlantingArea"
                  placeholder="最大"
                  clearable
                  style="width: 80px"
                />
              </div>
            </el-form-item>
            <el-form-item label="采收状态">
              <el-select
                v-model="recordFilter.harvested"
                placeholder="全部"
                clearable
                style="width: 100px"
              >
                <el-option label="已采收" :value="true" />
                <el-option label="未采收" :value="false" />
              </el-select>
            </el-form-item>
            <el-form-item label="种植日期">
              <el-date-picker
                v-model="recordTimeRange"
                type="datetimerange"
                range-separator="至"
                start-placeholder="开始"
                end-placeholder="结束"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 300px"
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :icon="Search" @click="onQueryRecords">查询</el-button>
              <el-button :icon="RefreshCw" @click="onResetRecords">重置</el-button>
            </el-form-item>
          </el-form>

          <div v-if="userStore.isAdmin" class="action-bar">
            <el-button
              type="danger"
              :icon="Trash2"
              :disabled="!selectedRecordIds.length"
              @click="handleBatchDeleteRecords"
            >批量删除 ({{ selectedRecordIds.length }})</el-button>
            <span class="action-hint">已选 {{ selectedRecordIds.length }} 条</span>
          </div>

          <div class="table-wrap table-wrap--records">
            <el-table
              :data="records"
              @selection-change="onRecordSelectionChange"
              border
              stripe
              size="small"
            >
              <el-table-column
                v-if="userStore.isAdmin"
                type="selection"
                width="48"
              />
              <el-table-column prop="id" label="ID" width="60" />
              <el-table-column label="作物ID" width="95">
                <template #default="{ row }">
                  <span class="crop-cell">
                    <Sprout :size="13" /> CID: {{ row.cropId ?? '-' }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column label="所属农场ID" width="105">
                <template #default="{ row }">
                  <router-link
                    v-if="row.farmId"
                    :to="`/farm/detail/${row.farmId}`"
                    class="link-cell"
                  >FID: {{ row.farmId }}</router-link>
                  <span v-else class="text-muted">-</span>
                </template>
              </el-table-column>
              <el-table-column label="种植面积(亩)" width="100">
                <template #default="{ row }">{{ row.plantingArea != null ? row.plantingArea : '-' }}</template>
              </el-table-column>
              <el-table-column label="预期产量(kg)" width="100">
                <template #default="{ row }">
                  <span class="text-muted">{{ row.expectedYield != null ? row.expectedYield : '-' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="实际产量(kg)" width="100">
                <template #default="{ row }">
                  <span v-if="row.actualYield != null" class="yield-cell">{{ row.actualYield }}</span>
                  <span v-else class="text-muted">-</span>
                </template>
              </el-table-column>
              <el-table-column label="采收状态" width="90">
                <template #default="{ row }">
                  <span
                    class="status-tag"
                    :class="`status--${getRecordStatus(row).key}`"
                  >{{ getRecordStatus(row).label }}</span>
                </template>
              </el-table-column>
              <el-table-column label="种植日期" width="140">
                <template #default="{ row }">{{ fmtDate(row.plantingDate) }}</template>
              </el-table-column>
              <el-table-column v-if="userStore.isAdmin" label="操作" width="100">
                <template #default="{ row }">
                  <div class="row-actions">
                    <button
                      class="btn-text btn-text--danger"
                      :title="'删除该种植记录'"
                      @click="handleDeleteRecord(row)"
                    >
                      <Trash2 :size="13" /> 删除
                    </button>
                  </div>
                </template>
              </el-table-column>
            </el-table>
            <div v-if="!records.length && !loadingRecords" class="empty-cell">暂无种植记录</div>
            <div v-if="records.length || totalRecords > 0" class="pagination-bar">
              <span class="pagination-bar__info">
                当前显示第 {{ (recordFilter.pageNum - 1) * recordFilter.pageSize + 1 }} - {{ Math.min(recordFilter.pageNum * recordFilter.pageSize, totalRecords) }} 条 / 共 {{ totalRecords }} 条
              </span>
              <el-pagination
                v-model:current-page="recordFilter.pageNum"
                v-model:page-size="recordFilter.pageSize"
                :page-sizes="[10, 20, 50, 100]"
                :total="totalRecords"
                layout="sizes, prev, pager, next, jumper"
                background
                @size-change="onQueryRecords"
                @current-change="onQueryRecords"
              />
            </div>
          </div>
        </div>
      </el-tab-pane>

      <!-- ============ 操作日志 ============ -->
      <el-tab-pane label="操作日志" name="logs">
        <LogList />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import {
  ShieldCheck, Users, UserCircle, Crown, Wheat, Sprout,
  ListChecks, Trash2, RefreshCw, Maximize, TrendingUp, KeyRound,
  Search
} from 'lucide-vue-next'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import {
  listUsers, listAllFarms, listAllRecords,
  updateUserRole, deleteUser, resetPassword,
  batchDeleteUsers, batchDeleteFarms, batchDeleteRecords
} from '@/api/admin'
import { fmtDate } from '@/utils/format'
import { getRecordStatus } from '@/utils/record'
import LogList from './LogList.vue'

const userStore = useUserStore()
const currentUserId = computed(() => userStore.user?.id)

const activeTab = ref('users')
const loading = ref(false)

const users = ref([])
const farms = ref([])
const records = ref([])

const loadingUsers = ref(false)
const loadingFarms = ref(false)
const loadingRecords = ref(false)

// 用户搜索
const userFilter = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  role: '',
  startTime: null,
  endTime: null
})
const userTimeRange = ref([])
const totalUsers = ref(0)

const buildUserParams = () => {
  const p = { pageNum: userFilter.pageNum, pageSize: userFilter.pageSize }
  if (userFilter.keyword && userFilter.keyword.trim()) p.keyword = userFilter.keyword.trim()
  if (userFilter.role && userFilter.role.trim()) p.role = userFilter.role.trim()
  if (userTimeRange.value && userTimeRange.value.length === 2) {
    p.startTime = userTimeRange.value[0]
    p.endTime = userTimeRange.value[1]
  }
  return p
}

// 派生统计
const superAdminCount = computed(() =>
  users.value.filter(u => u.role === 'super_admin').length
)
const adminCount = computed(() =>
  users.value.filter(u => u.role === 'admin').length
)
const normalUserCount = computed(() =>
  users.value.filter(u => !u.role || u.role === 'user').length
)
const totalArea = computed(() =>
  farms.value.reduce((sum, f) => sum + (Number(f.area) || 0), 0)
)
const uniqueOwners = computed(() =>
  new Set(farms.value.map(f => f.userId)).size
)
const totalYield = computed(() =>
  records.value.reduce((sum, r) => sum + (Number(r.actualYield) || 0), 0)
)
const harvestedCount = computed(() =>
  records.value.filter(r => r.actualYield != null).length
)

// 角色标签
const roleLabel = (role) => {
  if (role === 'super_admin') return '超级管理员'
  if (role === 'admin') return '运营管理员'
  return '普通用户'
}

// 选择集合
const selectedUserIds = ref([])
const selectedFarmIds = ref([])
const selectedRecordIds = ref([])

const onUserSelectionChange = (rows) => {
  selectedUserIds.value = rows.map(r => r.id)
}
const onFarmSelectionChange = (rows) => {
  selectedFarmIds.value = rows.map(r => r.id)
}
const onRecordSelectionChange = (rows) => {
  selectedRecordIds.value = rows.map(r => r.id)
}

// 农场搜索
const farmFilter = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  userId: null,
  minArea: null,
  maxArea: null,
  startTime: null,
  endTime: null
})
const farmTimeRange = ref([])
const totalFarms = ref(0)

const buildFarmParams = () => {
  const p = { pageNum: farmFilter.pageNum, pageSize: farmFilter.pageSize }
  if (farmFilter.keyword && farmFilter.keyword.trim()) p.keyword = farmFilter.keyword.trim()
  if (farmFilter.userId != null && farmFilter.userId !== '') p.userId = farmFilter.userId
  if (farmFilter.minArea != null && farmFilter.minArea !== '') p.minArea = farmFilter.minArea
  if (farmFilter.maxArea != null && farmFilter.maxArea !== '') p.maxArea = farmFilter.maxArea
  if (farmTimeRange.value && farmTimeRange.value.length === 2) {
    p.startTime = farmTimeRange.value[0]
    p.endTime = farmTimeRange.value[1]
  }
  return p
}

// 种植记录搜索
const recordFilter = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  farmId: null,
  cropId: null,
  minPlantingArea: null,
  maxPlantingArea: null,
  startDate: null,
  endDate: null,
  harvested: null
})
const recordTimeRange = ref([])
const totalRecords = ref(0)

const buildRecordParams = () => {
  const p = { pageNum: recordFilter.pageNum, pageSize: recordFilter.pageSize }
  if (recordFilter.keyword && recordFilter.keyword.trim()) p.keyword = recordFilter.keyword.trim()
  if (recordFilter.farmId != null && recordFilter.farmId !== '') p.farmId = recordFilter.farmId
  if (recordFilter.cropId != null && recordFilter.cropId !== '') p.cropId = recordFilter.cropId
  if (recordFilter.minPlantingArea != null && recordFilter.minPlantingArea !== '') p.minPlantingArea = recordFilter.minPlantingArea
  if (recordFilter.maxPlantingArea != null && recordFilter.maxPlantingArea !== '') p.maxPlantingArea = recordFilter.maxPlantingArea
  if (recordTimeRange.value && recordTimeRange.value.length === 2) {
    p.startDate = recordTimeRange.value[0]
    p.endDate = recordTimeRange.value[1]
  }
  if (recordFilter.harvested === true || recordFilter.harvested === false) {
    p.harvested = recordFilter.harvested
  }
  return p
}

// 加载数据
const fetchUsers = async () => {
  loadingUsers.value = true
  try {
    const { data } = await listUsers(buildUserParams())
    users.value = data.records || []
    totalUsers.value = data.total || 0
  } catch (e) {} finally {
    loadingUsers.value = false
  }
}

const onQueryUsers = () => {
  userFilter.pageNum = 1
  fetchUsers()
}

const onResetUsers = () => {
  userFilter.keyword = ''
  userFilter.role = ''
  userFilter.startTime = null
  userFilter.endTime = null
  userTimeRange.value = []
  userFilter.pageNum = 1
  fetchUsers()
}

const fetchFarms = async () => {
  loadingFarms.value = true
  try {
    const { data } = await listAllFarms(buildFarmParams())
    farms.value = data.records || []
    totalFarms.value = data.total || 0
  } catch (e) {} finally {
    loadingFarms.value = false
  }
}

const onQueryFarms = () => {
  farmFilter.pageNum = 1
  fetchFarms()
}

const onResetFarms = () => {
  farmFilter.keyword = ''
  farmFilter.userId = null
  farmFilter.minArea = null
  farmFilter.maxArea = null
  farmFilter.startTime = null
  farmFilter.endTime = null
  farmTimeRange.value = []
  farmFilter.pageNum = 1
  fetchFarms()
}
const fetchRecords = async () => {
  loadingRecords.value = true
  try {
    const { data } = await listAllRecords(buildRecordParams())
    records.value = data.records || []
    totalRecords.value = data.total || 0
  } catch (e) {} finally {
    loadingRecords.value = false
  }
}

const onQueryRecords = () => {
  recordFilter.pageNum = 1
  fetchRecords()
}

const onResetRecords = () => {
  recordFilter.keyword = ''
  recordFilter.farmId = null
  recordFilter.cropId = null
  recordFilter.minPlantingArea = null
  recordFilter.maxPlantingArea = null
  recordFilter.startDate = null
  recordFilter.endDate = null
  recordFilter.harvested = null
  recordTimeRange.value = []
  recordFilter.pageNum = 1
  fetchRecords()
}

const reloadAll = async () => {
  loading.value = true
  await Promise.allSettled([fetchUsers(), fetchFarms(), fetchRecords()])
  loading.value = false
}

const loadedTabs = new Set(['users'])
const onTabChange = async (tab) => {
  if (loadedTabs.has(tab)) return
  loadedTabs.add(tab)
  if (tab === 'farms') await fetchFarms()
  else if (tab === 'records') await fetchRecords()
}

// 修改角色
const handleRoleChange = async (u, newRole) => {
  const labels = { super_admin: '超级管理员', admin: '运营管理员', user: '普通用户' }
  const action = `设为${labels[newRole] || newRole}`
  await ElMessageBox.confirm(
    `确认将用户 "${u.username}" ${action}?`,
    '修改角色',
    { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }
  )
  try {
    await updateUserRole(u.id, newRole)
    ElMessage.success(`已${action}`)
    await fetchUsers()
  } catch (e) {}
}

// 删除用户
const handleDeleteUser = async (u) => {
  await ElMessageBox.confirm(
    `确认删除用户 "${u.username}"? 此操作不可恢复。`,
    '删除用户',
    { type: 'error', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
  try {
    await deleteUser(u.id)
    ElMessage.success('用户已删除')
    await fetchUsers()
  } catch (e) {}
}

// 重置密码
const handleResetPassword = async (u) => {
  await ElMessageBox.confirm(
    `确认将用户 "${u.username}" 的密码重置为 123456? 用户下次登录需使用新密码。`,
    '重置密码',
    { type: 'warning', confirmButtonText: '重置', cancelButtonText: '取消' }
  )
  try {
    await resetPassword(u.id)
    ElMessage.success('密码已重置为 123456')
  } catch (e) {}
}

// 批量删除用户
const handleBatchDeleteUsers = async () => {
  if (!selectedUserIds.value.length) return
  await ElMessageBox.confirm(
    `确认批量删除选中的 ${selectedUserIds.value.length} 个用户?\n超管和当前账号会被自动跳过,不可恢复。`,
    '批量删除用户',
    { type: 'error', confirmButtonText: '批量删除', cancelButtonText: '取消' }
  )
  try {
    const { data } = await batchDeleteUsers(selectedUserIds.value)
    const failedCount = data.failed?.length || 0
    ElMessage.success(`删除完成,成功 ${data.success} 个${failedCount ? `,跳过 ${failedCount} 个` : ''}`)
    if (failedCount) console.warn('批量删除用户跳过项:', data.failed)
    selectedUserIds.value = []
    await fetchUsers()
  } catch (e) {}
}

// 批量删除农场
const handleBatchDeleteFarms = async () => {
  if (!selectedFarmIds.value.length) return
  await ElMessageBox.confirm(
    `确认批量删除选中的 ${selectedFarmIds.value.length} 个农场?\n有关联作物/记录的农场会被自动跳过。`,
    '批量删除农场',
    { type: 'error', confirmButtonText: '批量删除', cancelButtonText: '取消' }
  )
  try {
    const { data } = await batchDeleteFarms(selectedFarmIds.value)
    const failedCount = data.failed?.length || 0
    ElMessage.success(`删除完成,成功 ${data.success} 个${failedCount ? `,跳过 ${failedCount} 个` : ''}`)
    if (failedCount) console.warn('批量删除农场跳过项:', data.failed)
    selectedFarmIds.value = []
    await fetchFarms()
  } catch (e) {}
}

// 删除单条农场(复用批量删除接口传单ID)
const handleDeleteFarm = async (f) => {
  await ElMessageBox.confirm(
    `确认删除农场 "${f.name}"?\n若该农场下存在作物/种植记录将自动跳过。`,
    '删除农场',
    { type: 'error', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
  try {
    const { data } = await batchDeleteFarms([f.id])
    const failedCount = data.failed?.length || 0
    if (data.success > 0) {
      ElMessage.success('农场已删除')
    } else {
      ElMessage.warning(`删除失败:${data.failed?.[0]?.reason || '该农场存在关联数据,已自动跳过'}`)
    }
    if (failedCount) console.warn('删除农场跳过项:', data.failed)
    await fetchFarms()
  } catch (e) {}
}

// 删除单条种植记录(复用批量删除接口传单ID)
const handleDeleteRecord = async (r) => {
  await ElMessageBox.confirm(
    `确认删除该种植记录(ID=${r.id})?`,
    '删除种植记录',
    { type: 'error', confirmButtonText: '删除', cancelButtonText: '取消' }
  )
  try {
    const { data } = await batchDeleteRecords([r.id])
    if (data.success > 0) {
      ElMessage.success('记录已删除')
    } else {
      ElMessage.warning(`删除失败:${data.failed?.[0]?.reason || '未知原因'}`)
    }
    await fetchRecords()
  } catch (e) {}
}

// 批量删除记录
const handleBatchDeleteRecords = async () => {
  if (!selectedRecordIds.value.length) return
  await ElMessageBox.confirm(
    `确认批量删除选中的 ${selectedRecordIds.value.length} 条种植记录?`,
    '批量删除种植记录',
    { type: 'error', confirmButtonText: '批量删除', cancelButtonText: '取消' }
  )
  try {
    const { data } = await batchDeleteRecords(selectedRecordIds.value)
    const failedCount = data.failed?.length || 0
    ElMessage.success(`删除完成,成功 ${data.success} 条${failedCount ? `,跳过 ${failedCount} 条` : ''}`)
    if (failedCount) console.warn('批量删除种植记录跳过项:', data.failed)
    selectedRecordIds.value = []
    await fetchRecords()
  } catch (e) {}
}

onMounted(() => {
  fetchUsers()
})
</script>

<style scoped lang="scss">
.admin-panel { padding-bottom: 32px; }

.head-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 24px;
}

.agri-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 20px;
  }
  :deep(.el-tabs__nav-wrap)::after {
    background: var(--agri-border);
    height: 1px;
  }
  :deep(.el-tabs__item) {
    font-size: 14px;
    color: var(--agri-text-muted);
    &.is-active { color: var(--agri-olive-dk); font-weight: 600; }
  }
  :deep(.el-tabs__active-bar) {
    background: var(--agri-olive);
  }
}

.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.tab-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 18px;
  padding: 0 6px;
  font-size: 11px;
  font-weight: 600;
  color: var(--agri-olive-dk);
  background: var(--agri-beige-dk);
  border-radius: var(--agri-radius-pill);
}

/* 统计卡片行 */
.stat-row {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 16px;
  margin-bottom: 24px;
}
.stat-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 18px 20px;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  color: var(--agri-olive-dk);
  text-align: center;
  transition: transform .2s, box-shadow .2s;
  &:hover {
    transform: translateY(-1px);
    box-shadow: var(--agri-shadow-md);
  }
  .stat-num {
    font-family: var(--agri-font-display);
    font-size: 28px;
    font-weight: 700;
    color: var(--agri-text);
    line-height: 1;
  }
  .stat-label {
    font-size: 12px;
    color: var(--agri-text-muted);
  }
}

/* 表格 */
.filter-bar {
  margin-bottom: 14px;
  :deep(.el-form-item) {
    margin-bottom: 8px;
  }
  :deep(.el-form-item__label) {
    color: var(--agri-text-soft);
    font-size: 13px;
  }
}
/* 搜索栏:6 个 form-item 在一行内整齐铺满,不够时优雅换行 */
.filter-bar--records {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  row-gap: 8px;
  column-gap: 14px;
  :deep(.el-form-item) {
    margin-bottom: 0;
    margin-right: 0;
  }
  :deep(.el-form-item__content) {
    flex: 0 0 auto;
  }
  :deep(.el-form-item:last-child) {
    margin-left: auto;
  }
}
.action-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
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
.range-input {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.range-sep {
  color: var(--agri-text-muted);
  font-size: 13px;
}
.batch-bar {
  margin-left: auto;
}
.table-wrap {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
  overflow: hidden;
  :deep(.el-table) {
    width: 100%;
  }
  :deep(.el-table__body-wrapper) {
    overflow-x: auto;
  }
}
/* 种植记录 tab:列多总宽超过容器,启用横向滚动,避免表头被裁剪 */
.table-wrap--records {
  overflow-x: auto;
  :deep(.el-table) {
    table-layout: fixed;
    width: 100% !important;
    min-width: 100%;
  }
  :deep(.el-table__inner-wrapper),
  :deep(.el-table__header-wrapper),
  :deep(.el-table__body-wrapper) {
    width: 100% !important;
    overflow: visible !important;
  }
  :deep(.el-table__body-wrapper) {
    overflow-x: auto !important;
  }
}
.empty-cell {
  text-align: center;
  padding: 40px 0;
  color: var(--agri-text-muted);
  font-size: 13px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.user-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  object-fit: cover;
  &.placeholder {
    display: flex;
    align-items: center;
    justify-content: center;
    background: var(--agri-beige-dk);
    color: var(--agri-stone);
  }
}

.role-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 10px;
  font-size: 11px;
  font-weight: 600;
  border-radius: var(--agri-radius-pill);
  &--super {
    color: var(--agri-cream);
    background: var(--agri-clay);
  }
  &--admin {
    color: var(--agri-cream);
    background: var(--agri-olive);
  }
  &--user {
    color: var(--agri-olive-dk);
    background: var(--agri-beige-dk);
  }
}

.text-muted { color: var(--agri-text-muted); }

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

.crop-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--agri-olive-dk);
  font-weight: 500;
}

.user-id-tag, .yield-cell {
  font-family: var(--agri-font-body);
  font-weight: 600;
  color: var(--agri-text);
}
.yield-cell { color: var(--agri-clay-dk); }

.link-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--agri-olive);
  text-decoration: none;
  font-weight: 500;
  &:hover { color: var(--agri-olive-dk); text-decoration: underline; }
}

/* 行操作按钮 */
.row-actions {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}
.btn-text {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 5px 10px;
  font-size: 12px;
  font-weight: 500;
  border: 1px solid transparent;
  border-radius: var(--agri-radius-xs);
  background: transparent;
  cursor: pointer;
  transition: all .15s;
  &:disabled {
    opacity: 0.4;
    cursor: not-allowed;
  }
  &--primary {
    color: var(--agri-olive-dk);
    background: var(--agri-beige-dk);
    &:not(:disabled):hover { background: var(--agri-olive); color: var(--agri-cream); }
  }
  &--info {
    color: var(--agri-info);
    background: rgba(107, 122, 143, 0.1);
    &:not(:disabled):hover { background: var(--agri-info); color: var(--agri-cream); }
  }
  &--danger {
    color: var(--agri-clay);
    background: rgba(184, 85, 61, 0.08);
    &:not(:disabled):hover { background: var(--agri-clay); color: var(--agri-cream); }
  }
}

.pagination-bar {
  margin-top: 48px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 16px;
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-md);
}
.pagination-bar__info {
  font-size: 12px;
  color: var(--agri-text-muted);
}
</style>
