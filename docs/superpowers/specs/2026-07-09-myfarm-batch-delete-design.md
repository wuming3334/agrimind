# 我的农场 / 种植记录 批量删除 — 设计文档

- 日期：2026-07-09
- 范围：普通用户菜单「农场管理」下的「我的农场」(`/farm/list`) 和「种植记录」(`/farm/records`) 两个页面
- 不含：管理后台 `AdminPanel` 的批量删除（已实现）

---

## 1. 目标

让普通用户在自己的「我的农场」和「种植记录」页面，能够一次选中多条记录后批量删除，避免重复点 N 次单条删除按钮。

---

## 2. 架构与数据流

```
FarmList.vue ─┐
              ├─ 工具栏"批量管理"开关 → 复选框选中 → 顶部"批量删除(N)"按钮
RecordList.vue┘                                                           │
                                                                          ▼
                                                          ElMessageBox.confirm 确认
                                                                          │
                                                                          ▼
                                              POST /api/farms/batch-delete   (ids: [...])
                                              POST /api/records/batch-delete (ids: [...])
                                                                          │
                                                                          ▼
                                              FarmService / RecordService 循环处理
                                                                          │
                                                                          ▼
                                              BatchOperationResult { success, failed[] }
                                                                          │
                                                                          ▼
                                              ElMessage 展示汇总 + failed 详情入 console
                                                                          │
                                                                          ▼
                                                  清空选中、刷新列表
```

---

## 3. 后端设计

### 3.1 新增端点

| Controller | 方法 | 路径 | 注解 |
|---|---|---|---|
| `FarmController` | `POST` | `/api/farms/batch-delete` | `@OperationLog("批量删除我的农场")` |
| `RecordController` | `POST` | `/api/records/batch-delete` | `@OperationLog("批量删除我的种植记录")` |

请求体与 admin 端共用 `BatchIdsRequest`（`{ ids: [...] }`），响应复用 `BatchOperationResult`（`{ success, failed: [{id, reason}] }`）。

### 3.2 FarmService.batchDeleteFarms

```java
@Transactional
public BatchOperationResult batchDeleteFarms(List<Long> ids) {
    BatchOperationResult result = BatchOperationResult.of();
    if (ids == null || ids.isEmpty()) return result;
    Long userId = UserContext.getUserId();

    for (Long id : ids) {
        if (id == null) continue;
        Farm f = farmMapper.selectById(id);
        if (f == null) { result.addFailure(id, "农场不存在"); continue; }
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
        // 检查记录引用(与单删一致)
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

### 3.3 RecordService.batchDeleteRecords

```java
@Transactional
public BatchOperationResult batchDeleteRecords(List<Long> ids) {
    BatchOperationResult result = BatchOperationResult.of();
    if (ids == null || ids.isEmpty()) return result;
    Long userId = UserContext.getUserId();

    for (Long id : ids) {
        if (id == null) continue;
        PlantingRecord r = recordMapper.selectById(id);
        if (r == null) { result.addFailure(id, "种植记录不存在"); continue; }
        try {
            // 归属校验:抛异常时归为失败项,不中断整体
            Farm farm = farmService.get(r.getFarmId()); // 不属于自己的会抛 FORBIDDEN
            if (!farm.getUserId().equals(userId)) {
                result.addFailure(id, "无权操作该记录");
                continue;
            }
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

**注意**：单条 `BusinessException` 走 `addFailure` 被 try-catch 吞掉,不会从方法体逃逸,因此 `farmService.get` 抛的「无权访问」等业务异常被安全隔离;`@Transactional` 在方法返回时整体提交,符合"单条失败不阻塞整体"的预期(与 admin 端点行为一致)。`farmService.get` 内部已做归属校验,等同于「跨用户 → 失败」分支。

### 3.4 操作日志

`@OperationLog` 注解配合 AOP + `ApplicationEventPublisher` 异步落 `operation_log` 表（已有机制，无需新增代码）。

---

## 4. 前端设计

### 4.1 FarmList.vue（卡片）

- **状态**：`batchMode: ref(false)`、`selectedIds: ref([])`
- **工具栏** 新增「批量管理」开关按钮（`lucide-vue-next` 的 `ListChecks` 图标）：
  ```vue
  <el-button :type="batchMode ? 'primary' : 'default'" @click="toggleBatchMode">
    <ListChecks :size="14" style="margin-right:4px" />
    {{ batchMode ? '退出批量' : '批量管理' }}
  </el-button>
  ```
- **`batchMode = true` 时**：
  - 卡片左上角显示 `<el-checkbox>` 绑定 `selectedIds`（`:model-value="selectedIds.includes(f.id)"` + `@change="toggleSelect(f.id, $event)"`）
  - 卡片**不可点击**进入详情（`@click="batchMode ? null : $router.push(...)"`）
  - 顶部新增批量操作栏：
    ```vue
    <transition name="fade">
      <div v-if="batchMode" class="batch-bar">
        <span>已选 {{ selectedIds.length }} 个农场</span>
        <el-button type="danger" :disabled="!selectedIds.length" @click="handleBatchDelete">
          <Trash2 :size="14" style="margin-right:4px" />
          批量删除 ({{ selectedIds.length }})
        </el-button>
        <el-button text @click="selectedIds = []">清空选择</el-button>
      </div>
    </transition>
    ```
- **`handleBatchDelete`**：
  ```js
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
      ElMessage.success(`删除完成,成功 ${data.success} 个${failedCount ? `,跳过 ${failedCount } 个` : ''}`)
      if (failedCount) console.warn('跳过项:', data.failed)
      selectedIds.value = []
      batchMode.value = false
      fetchList()
    } catch (e) { /* 用户取消或网络错 */ }
  }
  ```
- **样式**：`.batch-bar` 复用 `AdminPanel` 的 action-bar 视觉（背景色、padding、border-radius）

### 4.2 RecordList.vue（表格）

- `<el-table>` 加 `:row-key="row => row.id"`
- 首列加 `<el-table-column type="selection" width="48" />`
- 监听 `@selection-change="selectedIds = $event.map(r => r.id)"`
- 工具栏 `head-actions` 区域加批量删除按钮（与新增记录并排）：
  ```vue
  <el-button
    type="danger"
    :icon="Trash2"
    :disabled="!selectedIds.length"
    @click="handleBatchDelete"
  >
    批量删除 ({{ selectedIds.length }})
  </el-button>
  ```
- `handleBatchDelete` 同 FarmList，调用 `batchDeleteRecords`

### 4.3 API 封装

`src/api/farm.js`：
```js
export const batchDeleteFarms = (ids) =>
    request.post('/farms/batch-delete', { ids })
```

`src/api/record.js`：
```js
export const batchDeleteRecords = (ids) =>
    request.post('/records/batch-delete', { ids })
```

---

## 5. 边界 / 错误 / 日志

| 场景 | 行为 |
|---|---|
| 空选 | 按钮 `:disabled` |
| 跨用户 id | 后端 `addFailure("无权操作")`，前端仅展示总数 |
| 农场有关联作物 | 后端 `addFailure("存在关联作物,请先删除作物")` |
| 农场有关联记录 | 后端 `addFailure("存在关联种植记录,请先删除种植记录")` |
| 单条 DB 异常 | 单条 try-catch 吞掉，整批继续，最终 failed 列表返回 |
| 操作日志 | `@OperationLog` → AOP → Spring Event → 异步落 `operation_log` 表 |
| 逻辑删除 | 复用 `@TableLogic`（Farm / PlantingRecord 已有 deleted 字段） |

---

## 6. 涉及文件清单

### 后端
- `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\service\FarmService.java` — 新增 `batchDeleteFarms`
- `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\service\RecordService.java` — 新增 `batchDeleteRecords`
- `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\controller\FarmController.java` — 新增 `POST /api/farms/batch-delete`
- `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\controller\RecordController.java` — 新增 `POST /api/records/batch-delete`

### 前端
- `d:\zhihuinongye\agrimind-web\src\api\farm.js` — 新增 `batchDeleteFarms`
- `d:\zhihuinongye\agrimind-web\src\api\record.js` — 新增 `batchDeleteRecords`
- `d:\zhihuinongye\agrimind-web\src\views\farm\FarmList.vue` — 工具栏开关 + 卡片复选框 + 批量删除
- `d:\zhihuinongye\agrimind-web\src\views\farm\RecordList.vue` — 表格选择列 + 批量删除按钮

### 复用（不修改）
- `com.agrimind.common.dto.BatchOperationResult`
- `com.agrimind.admin.dto.BatchIdsRequest`
- `@OperationLog` 注解 + AOP 切面 + 监听器

---

## 7. 验证清单

1. **我的农场** — 选 2 个无关联的农场 → 批量删 → 提示"成功 2 个" → 列表减少
2. **我的农场** — 选 1 个有作物的 + 1 个干净的 → 弹框确认 → 提示"成功 1 个,跳过 1 个" → 干净的删除，有作物的仍在
3. **我的农场** — 选 0 个 → 按钮 disabled
4. **种植记录** — 选 3 条 → 批量删 → 成功 → 列表减少
5. **种植记录** — 表格全选 / 翻页是否保持已选（用 `row-key` 即可）
6. **操作日志** — admin 后台「操作日志」tab 能看到 `批量删除我的农场` / `批量删除我的种植记录` 两条记录
7. **构建** — 后端 `mvn compile` 成功；前端 `npm run build` 成功
8. **服务重启** — 后端 Spring Boot 重启，新接口 `swagger-ui` 可访问

---

## 8. 实施顺序

1. 后端 `FarmService.batchDeleteFarms` + 单测（手动 curl 验证）
2. 后端 `RecordService.batchDeleteRecords` + 单测
3. 后端 Controller 加端点
4. 前端 API 封装
5. 前端 `RecordList.vue` 改造（表格选择列）
6. 前端 `FarmList.vue` 改造（卡片开关模式）
7. E2E 验证 + 操作日志落库验证
