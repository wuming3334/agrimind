# 我的农场 / 种植记录 批量删除 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在普通用户的「我的农场」(/farm/list) 和「种植记录」(/farm/records) 两个页面加入批量删除能力，复用现有 `BatchIdsRequest`/`BatchOperationResult`，业务规则与单条删除保持一致。

**Architecture:** 后端在 `FarmService`/`RecordService` 新增 `batchDelete*` 方法（含归属校验 + 与单删一致的关联检查），在 `FarmController`/`RecordController` 加 `POST /api/farms/batch-delete` 和 `POST /api/records/batch-delete` 端点；前端 `RecordList` 用 el-table 选择列，`FarmList` 用工具栏切换的卡片选择模式 + 复选框 + 顶部批量操作栏。

**Tech Stack:** Spring Boot 3.2.5、MyBatis-Plus 3.5.x、Vue 3 + Vite、Element Plus。

---

## File Structure

| 文件 | 改动类型 | 职责 |
|---|---|---|
| `agrimind-server/src/main/java/com/agrimind/farm/service/FarmService.java` | 修改 | 新增 `batchDeleteFarms` |
| `agrimind-server/src/main/java/com/agrimind/farm/service/RecordService.java` | 修改 | 新增 `batchDeleteRecords` |
| `agrimind-server/src/main/java/com/agrimind/farm/controller/FarmController.java` | 修改 | 新增 `POST /api/farms/batch-delete` |
| `agrimind-server/src/main/java/com/agrimind/farm/controller/RecordController.java` | 修改 | 新增 `POST /api/records/batch-delete` |
| `agrimind-web/src/api/farm.js` | 修改 | 新增 `batchDeleteFarms` |
| `agrimind-web/src/api/record.js` | 修改 | 新增 `batchDeleteRecords` |
| `agrimind-web/src/views/farm/FarmList.vue` | 修改 | 工具栏开关 + 卡片复选框 + 批量删除 |
| `agrimind-web/src/views/farm/RecordList.vue` | 修改 | 表格选择列 + 批量删除按钮 |

复用（不修改）：`com.agrimind.common.dto.BatchOperationResult`、`com.agrimind.admin.dto.BatchIdsRequest`、`@OperationLog` AOP。

---

## Task 1: FarmService.batchDeleteFarms

**Files:**
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\service\FarmService.java:1-30`（imports）
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\service\FarmService.java:125-130`（在 `delete` 之后插入新方法）

- [ ] **Step 1: 添加 import**

在 `FarmService.java` 顶部 import 区追加：

```java
import com.agrimind.common.dto.BatchOperationResult;
```

（其余 import `Farm`/`Crop`/`PlantingRecord`/`LambdaQueryWrapper` 已存在，不重复添加）

- [ ] **Step 2: 在 `delete(Long id)` 方法之后插入 `batchDeleteFarms`**

定位：现有 `delete` 方法结束的 `}` 之后、`checkOwner` 之前。

新增方法：

```java
    /**
     * 批量删除我的农场
     * <p>
     * 规则:
     * <ul>
     *   <li>非当前用户农场 → 跳过并报告</li>
     *   <li>有作物/记录引用 → 跳过并报告</li>
     *   <li>单条失败不阻塞整体,失败明细返回</li>
     * </ul>
     */
    @Transactional
    public BatchOperationResult batchDeleteFarms(List<Long> ids) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;
        Long userId = UserContext.getUserId();

        for (Long id : ids) {
            if (id == null) continue;
            Farm f = farmMapper.selectById(id);
            if (f == null) {
                result.addFailure(id, "农场不存在");
                continue;
            }
            if (!f.getUserId().equals(userId)) {
                result.addFailure(id, "无权操作该农场");
                continue;
            }
            // 检查作物引用(与单删一致)
            Long cropCount = cropMapper.selectCount(
                    new LambdaQueryWrapper<Crop>().eq(Crop::getFarmId, id));
            if (cropCount != null && cropCount > 0) {
                result.addFailure(id, "存在关联作物,请先删除作物");
                continue;
            }
            // 检查种植记录引用(与单删一致)
            Long recCount = recordMapper.selectCount(
                    new LambdaQueryWrapper<PlantingRecord>().eq(PlantingRecord::getFarmId, id));
            if (recCount != null && recCount > 0) {
                result.addFailure(id, "存在关联种植记录,请先删除种植记录");
                continue;
            }
            try {
                farmMapper.deleteById(id);
                result.addSuccess();
                log.info("[批量删除我的农场] id={}, userId={}", id, userId);
            } catch (Exception e) {
                log.error("[批量删除我的农场失败] id={}", id, e);
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }
```

- [ ] **Step 3: 编译验证**

```bash
cd d:\zhihuinongye
mvn -pl agrimind-server -am compile -q
```

Expected: `BUILD SUCCESS`,无编译错误。

- [ ] **Step 4: Commit**

```bash
cd d:\zhihuinongye
git add agrimind-server/src/main/java/com/agrimind/farm/service/FarmService.java
git commit -m "feat(farm): FarmService.batchDeleteFarms 用户维度批量删除"
```

---

## Task 2: RecordService.batchDeleteRecords

**Files:**
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\service\RecordService.java:1-19`（imports）
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\service\RecordService.java:125-128`（在 `delete` 之后插入新方法）

- [ ] **Step 1: 添加 import**

在 `RecordService.java` 顶部 import 区追加：

```java
import com.agrimind.common.dto.BatchOperationResult;
import com.agrimind.common.exception.BusinessException;
```

（`Farm`、`BusinessException` 中 `BusinessException` 不在现有 import 列表中,需新增；`UserContext`、`PlantingRecord`、`Crop` 等已存在）

- [ ] **Step 2: 在 `delete(Long id)` 方法之后插入 `batchDeleteRecords`**

定位：现有 `delete` 方法结束的 `}` 之后、`toVO` 之前。

新增方法：

```java
    /**
     * 批量删除我的种植记录
     * <p>
     * 规则:
     * <ul>
     *   <li>非当前用户农场下的记录 → 跳过并报告</li>
     *   <li>单条失败不阻塞整体,失败明细返回</li>
     * </ul>
     * <p>
     * farmService.get() 内部已做归属校验,BusinessException 被 try-catch 吞掉,不会逃逸方法体
     */
    @Transactional
    public BatchOperationResult batchDeleteRecords(List<Long> ids) {
        BatchOperationResult result = BatchOperationResult.of();
        if (ids == null || ids.isEmpty()) return result;
        Long userId = UserContext.getUserId();

        for (Long id : ids) {
            if (id == null) continue;
            PlantingRecord r = recordMapper.selectById(id);
            if (r == null) {
                result.addFailure(id, "种植记录不存在");
                continue;
            }
            try {
                farmService.get(r.getFarmId()); // 归属校验: 越权时抛 FORBIDDEN
                recordMapper.deleteById(id);
                result.addSuccess();
                log.info("[批量删除我的种植记录] id={}, userId={}", id, userId);
            } catch (BusinessException be) {
                result.addFailure(id, be.getMessage());
            } catch (Exception e) {
                log.error("[批量删除我的种植记录失败] id={}", id, e);
                result.addFailure(id, e.getMessage());
            }
        }
        return result;
    }
```

- [ ] **Step 3: 编译验证**

```bash
cd d:\zhihuinongye
mvn -pl agrimind-server -am compile -q
```

Expected: `BUILD SUCCESS`。

- [ ] **Step 4: Commit**

```bash
cd d:\zhihuinongye
git add agrimind-server/src/main/java/com/agrimind/farm/service/RecordService.java
git commit -m "feat(record): RecordService.batchDeleteRecords 用户维度批量删除"
```

---

## Task 3: FarmController + RecordController 批量端点

**Files:**
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\controller\FarmController.java:1-16`（imports）+ `60-62`（end）
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\controller\RecordController.java:1-14`（imports）+ `65-68`（end）

- [ ] **Step 1: FarmController 添加 import**

在 `import` 区域追加（按字母顺序）：

```java
import com.agrimind.admin.dto.BatchIdsRequest;
import com.agrimind.common.dto.BatchOperationResult;
```

- [ ] **Step 2: FarmController 在 `delete` 方法后插入端点**

定位：现有 `delete` 方法结束的 `}` 之后、类的 `}` 之前。

新增端点：

```java
    @Operation(summary = "批量删除我的农场")
    @OperationLog("批量删除我的农场")
    @PostMapping("/batch-delete")
    public Result<BatchOperationResult> batchDeleteFarms(@RequestBody @Valid BatchIdsRequest req) {
        return Result.success(farmService.batchDeleteFarms(req.getIds()));
    }
```

- [ ] **Step 3: RecordController 添加 import**

在 `import` 区域追加：

```java
import com.agrimind.admin.dto.BatchIdsRequest;
import com.agrimind.common.dto.BatchOperationResult;
```

- [ ] **Step 4: RecordController 在 `delete` 方法后插入端点**

定位：现有 `delete` 方法结束的 `}` 之后、类的 `}` 之前。

新增端点：

```java
    @Operation(summary = "批量删除我的种植记录")
    @OperationLog("批量删除我的种植记录")
    @PostMapping("/batch-delete")
    public Result<BatchOperationResult> batchDeleteRecords(@RequestBody @Valid BatchIdsRequest req) {
        return Result.success(recordService.batchDeleteRecords(req.getIds()));
    }
```

- [ ] **Step 5: 编译验证**

```bash
cd d:\zhihuinongye
mvn -pl agrimind-server -am compile -q
```

Expected: `BUILD SUCCESS`。

- [ ] **Step 6: Commit**

```bash
cd d:\zhihuinongye
git add agrimind-server/src/main/java/com/agrimind/farm/controller/
git commit -m "feat(controller): 批量删除我的农场/种植记录 端点"
```

---

## Task 4: 后端启动 + curl 接口验证

**Files:** 无（仅验证）

- [ ] **Step 1: 启动后端**

```bash
cd d:\zhihuinongye\agrimind-server
mvn spring-boot:run
```

后端在 `http://localhost:8080` 启动,等待 `Started AgrimindApplication` 日志。**后台运行**此命令。

- [ ] **Step 2: 登录拿 token**

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"your_username","password":"your_password"}' \
  | Tee-Object -FilePath "$env:TEMP\agri_token.json" | Out-Null
$TOKEN = (Get-Content "$env:TEMP\agri_token.json" | ConvertFrom-Json).data.token
Write-Host "TOKEN length: $($TOKEN.Length)"
```

**注意**:`$TOKEN` 变量仅在当前 powershell 会话内有效,Task 4 后续步骤请保持在同一终端执行。

- [ ] **Step 3: 准备测试数据(可选)**

若本地已有用户/农场/记录可跳过此步。否则用以下 SQL 准备：

```sql
-- 假设 user_id=1, 已有 farm_id=10, 11, 12
-- farm 10 有关联作物
-- farm 11 无关联
-- farm 12 有关联记录
```

- [ ] **Step 4: 调用批量删除农场接口**

```bash
curl -s -X POST http://localhost:8080/api/farms/batch-delete \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"ids":[10, 11, 12]}'
```

Expected: 返回 `code: 200`,`data.success=1`(假设只有 11 能删),`data.failed` 包含 10/12 的失败原因。

- [ ] **Step 5: 调用批量删除记录接口**

```bash
curl -s -X POST http://localhost:8080/api/records/batch-delete \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{"ids":[100, 101, 102]}'
```

Expected: `code: 200`,`data.success` 与 `data.failed` 正常返回。

- [ ] **Step 6: 跨用户越权测试(关键)**

切到另一个用户登录拿 token2,调用上一步刚删的 id:

```bash
curl -s -X POST http://localhost:8080/api/farms/batch-delete \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token2>" \
  -d '{"ids":[<其他用户的 farm id>]}'
```

Expected: 全部 `failed`,理由含「无权操作该农场」。

- [ ] **Step 7: 停掉后端**

在跑 `mvn spring-boot:run` 的终端按 `Ctrl+C`。

---

## Task 5: 前端 API 封装

**Files:**
- Modify: `d:\zhihuinongye\agrimind-web\src\api\farm.js:1-12`（在 `deleteFarm` 之后追加）
- Modify: `d:\zhihuinongye\agrimind-web\src\api\record.js:1-13`（在 `deleteRecord` 之后追加）

- [ ] **Step 1: farm.js 添加 `batchDeleteFarms`**

在 `deleteFarm` 那一行后追加：

```js
export const batchDeleteFarms = (ids) =>
    request.post('/farms/batch-delete', { ids })
```

最终 farm.js 末尾应包含：

```js
import request from './request'

export const listFarms = (keyword) => {
    const params = {}
    if (keyword) params.keyword = keyword
    return request.get('/farms', { params })
}
export const getFarm = (id) => request.get(`/farms/${id}`)
export const createFarm = (data) => request.post('/farms', data)
export const updateFarm = (id, data) => request.put(`/farms/${id}`, data)
export const deleteFarm = (id) => request.delete(`/farms/${id}`)
export const batchDeleteFarms = (ids) =>
    request.post('/farms/batch-delete', { ids })
export const getReminders = () => request.get('/farm/reminders')
```

- [ ] **Step 2: record.js 添加 `batchDeleteRecords`**

在 `deleteRecord` 那一行后追加：

```js
export const batchDeleteRecords = (ids) =>
  request.post('/records/batch-delete', { ids })
```

最终 record.js 末尾应包含：

```js
import request from './request'

/** 全局分页查询种植记录(可按 farmId 筛选) */
export const pageRecords = (params) => request.get('/records', { params })

/** 某农场的种植记录分页 */
export const pageFarmRecords = (farmId, params) =>
  request.get(`/farms/${farmId}/records`, { params })

export const getRecord = (id) => request.get(`/records/${id}`)
export const createRecord = (farmId, data) => request.post(`/farms/${farmId}/records`, data)
export const updateRecord = (id, data) => request.put(`/records/${id}`, data)
export const deleteRecord = (id) => request.delete(`/records/${id}`)
export const batchDeleteRecords = (ids) =>
  request.post('/records/batch-delete', { ids })
```

- [ ] **Step 3: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-web/src/api/farm.js agrimind-web/src/api/record.js
git commit -m "feat(api): batchDeleteFarms / batchDeleteRecords API 封装"
```

---

## Task 6: RecordList.vue 表格选择列 + 批量删除

**Files:**
- Modify: `d:\zhihuinongye\agrimind-web\src\views\farm\RecordList.vue:1-164`（template + script）

- [ ] **Step 1: 修改 script import + 添加状态**

替换 import 行：

```js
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
```

- [ ] **Step 2: 在 `handleDelete` 函数后添加 `handleBatchDelete`**

定位：在 `handleDelete` 之后、`onMounted` 之前插入。

```js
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
```

- [ ] **Step 3: 修改 template 工具栏,加批量删除按钮**

定位：在 `<div class="head-actions">` 中,`新增记录` 按钮前插入。

```vue
        <el-button
          type="danger"
          :icon="Trash2"
          :disabled="!selectedIds.length"
          @click="handleBatchDelete"
        >批量删除 ({{ selectedIds.length }})</el-button>
```

- [ ] **Step 4: 修改 `<el-table>`,加 `:row-key` 和 `@selection-change`**

定位：找到 `<el-table v-if="records.length" :data="records" stripe class="table">` 这一行。

替换为：

```vue
      <el-table
        v-if="records.length"
        :data="records"
        stripe
        class="table"
        :row-key="row => row.id"
        @selection-change="rows => selectedIds = rows.map(r => r.id)"
      >
        <el-table-column type="selection" width="48" />
```

- [ ] **Step 5: 构建验证**

```bash
cd d:\zhihuinongye\agrimind-web
npm run build
```

Expected: `built in xxx ms` 无报错。

- [ ] **Step 6: Commit**

```bash
cd d:\zhihuinongye
git add agrimind-web/src/views/farm/RecordList.vue
git commit -m "feat(record): RecordList 表格选择列 + 批量删除按钮"
```

---

## Task 7: FarmList.vue 卡片选择模式

**Files:**
- Modify: `d:\zhihuinongye\agrimind-web\src\views\farm\FarmList.vue:1-153`（template + script + style）

- [ ] **Step 1: 修改 script import + 添加状态**

替换 import 行：

```js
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
```

- [ ] **Step 2: 添加 `toggleBatchMode` 与 `handleBatchDelete` 函数**

定位：在 `handleDelete` 函数之后插入。

```js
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
```

- [ ] **Step 3: 修改 template 工具栏,加批量管理开关 + 批量操作栏**

定位：找到 `<div class="head-actions">` 块,把它整个替换为：

```vue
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
```

- [ ] **Step 4: 修改卡片 `@click`,避免选择模式下误跳转**

定位：找到 `class="farm-card agri-stagger"` 这一行,完整替换为：

```vue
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
```

**注意**：外层 `<div v-if="farms.length" class="farm-grid">` 保留不变。

- [ ] **Step 5: 添加样式**

定位：在 `<style scoped lang="scss">` 块的末尾(`@media` 之后如有则放最后),追加：

```scss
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
```

- [ ] **Step 6: 构建验证**

```bash
cd d:\zhihuinongye\agrimind-web
npm run build
```

Expected: `built in xxx ms` 无报错。

- [ ] **Step 7: Commit**

```bash
cd d:\zhihuinongye
git add agrimind-web/src/views/farm/FarmList.vue
git commit -m "feat(farm): FarmList 卡片选择模式 + 批量删除"
```

---

## Task 8: 端到端 UI 验证

**Files:** 无

- [ ] **Step 1: 启动后端**

```bash
cd d:\zhihuinongye\agrimind-server
mvn spring-boot:run
```

- [ ] **Step 2: 启动前端**

```bash
cd d:\zhihuinongye\agrimind-web
npm run dev
```

前端 dev server 在 `http://localhost:5173`(或 5174,看 vite 配置),打开浏览器登录。

- [ ] **Step 3: 验证「我的农场」批量删除**

1. 访问 `/farm/list`
2. 点击「批量管理」按钮 → 卡片左上角出现复选框
3. 选中 2 个无关联的农场 → 顶部「批量删除 (2)」按钮启用
4. 点击 → 确认弹框 → 确认 → 提示「成功 2 个」→ 列表减少 2 项
5. 再选 1 个有作物的 + 1 个干净的 → 批量删 → 提示「成功 1 个,跳过 1 个」,控制台输出 skipped 详情
6. 点「退出批量」→ 复选框消失,卡片恢复点击跳详情

- [ ] **Step 4: 验证「种植记录」批量删除**

1. 访问 `/farm/records`
2. 表格首列出现复选框
3. 勾选 3 条 → 「批量删除 (3)」按钮启用
4. 点击 → 确认 → 提示「成功 3 条」→ 表格减少 3 条
5. 翻页: 翻到下一页,已选状态是否丢失(预期丢失,这是 el-table 默认行为,无需解决)

- [ ] **Step 5: 验证操作日志**

1. 退出当前用户,以 super_admin 登录
2. 访问 `/admin` → 「操作日志」tab
3. 筛选 module=「我的农场」或关键字「批量删除」,应看到至少 2 条记录:
   - `批量删除我的农场`
   - `批量删除我的种植记录`

- [ ] **Step 6: 关闭前后端**

两个 dev 进程 `Ctrl+C` 停止。

---

## 验证完成确认

- [ ] 后端 `mvn compile` 通过(Task 1/2/3)
- [ ] 跨用户越权 API 拒绝(Task 4 Step 6)
- [ ] 前端 `npm run build` 通过(Task 6/7)
- [ ] 我的农场批量删除功能 UI 正常(Task 8 Step 3)
- [ ] 种植记录批量删除功能 UI 正常(Task 8 Step 4)
- [ ] 操作日志正确记录(Task 8 Step 5)
