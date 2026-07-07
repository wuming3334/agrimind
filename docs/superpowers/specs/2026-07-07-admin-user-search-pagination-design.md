# 管理后台 用户管理 总览 搜索 + 分页 设计

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 在「管理后台」→「用户管理」tab 加和「农场总览」「种植记录总览」「操作日志」完全一致的多条件搜索框 + 分页条(支持页码跳转),保持管理后台四个 tab 的统一体验。现有 client 端过滤(`userFilter` ref + `filteredUsers` computed)改为 server 端分页条件查询。

**背景:**
- 「农场总览」:已实现 ✓ (`Page<Farm>`, 关键字/UID/面积/时间 + jumper)
- 「种植记录总览」:已实现 ✓ (`Page<PlantingRecord>`, 关键字/FID/CID/面积/日期/采收 + jumper)
- 「操作日志」:已实现 ✓ (`Page<OperationLog>`, 模块/用户名/状态/时间 + jumper)
- 「用户管理」:❌ 当前是 client 端过滤,没有分页框,大量数据下卡顿且无法精确定位

**Architecture:**
- 后端扩展 `GET /api/admin/users`,接受 `UserQuery` 条件,返回 `Page<UserVO>` 分页结构
- 前端 users tab 沿用 farms/records tab 的 Element Plus 风格,加「查询」「重置」按钮 + el-pagination 带 jumper
- 用户名/昵称/UID 模糊匹配在 server 端完成,客户端只展示当前页

**Tech Stack:**
- 后端:Spring Boot 3.2.5 + MyBatis Plus 3.5.7(沿用)
- 前端:Vue 3.4 + Element Plus + Vite 5.4(沿用)

---

## 文件结构

### 后端 (Java)

**新增:**
- `agrimind-server/src/main/java/com/agrimind/admin/dto/UserQuery.java` — 用户查询条件 DTO(含分页)

**修改:**
- `agrimind-server/src/main/java/com/agrimind/admin/controller/AdminController.java` — `listUsers` 接收 `UserQuery`,返回 `Page<UserVO>`
- `agrimind-server/src/main/java/com/agrimind/admin/service/AdminService.java` — `listUsers` 改为接收条件,内部构建 `LambdaQueryWrapper`,`userMapper.selectPage` 返回 `Page<User>`,再 map 成 `UserVO`

### 前端 (Vue)

**修改:**
- `agrimind-web/src/views/admin/AdminPanel.vue` — users tab 加 filter-bar(关键字/角色/时间范围、查询/重置按钮) + el-pagination 带 jumper;`userFilter` 改为 reactive + `totalUsers` 状态
- `agrimind-web/src/api/admin.js` — `listUsers(params)` 接收查询参数

---

## 数据契约

### UserQuery DTO
| 字段 | 类型 | 说明 |
|---|---|---|
| `pageNum` | Long | 默认 1 |
| `pageSize` | Long | 默认 20 |
| `keyword` | String | 模糊匹配 `username` / `nickname` / 数字时匹配 `id`,空时跳过 |
| `role` | String | 精确匹配 `user`/`admin`/`super_admin`,空时跳过 |
| `startTime` | LocalDateTime | 创建时间下限,`create_time >= startTime` |
| `endTime` | LocalDateTime | 创建时间上限,`create_time <= endTime` |

### 后端响应
```json
{
  "code": 200,
  "data": {
    "records": [
      { "id": 1, "username": "...", "nickname": "...", "phone": "...", "avatar": "...", "role": "user", "createTime": "..." }
    ],
    "total": 123,
    "current": 1,
    "size": 20
  }
}
```

---

## 任务列表

### Task 1: 创建 UserQuery DTO

**Files:**
- Create: `agrimind-server/src/main/java/com/agrimind/admin/dto/UserQuery.java`

- [ ] **Step 1: 编写 DTO**

```java
package com.agrimind.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户查询条件(管理后台)
 *
 * @author AgriMind
 */
@Data
public class UserQuery {

    private Long pageNum = 1L;
    private Long pageSize = 20L;

    /** 关键字(模糊匹配 username / nickname;纯数字时按 id 精确匹配) */
    private String keyword;

    /** 角色(精确): user / admin / super_admin */
    private String role;

    /** 创建时间下限 */
    private LocalDateTime startTime;

    /** 创建时间上限 */
    private LocalDateTime endTime;
}
```

- [ ] **Step 2: 验证编译**

运行: `mvn -f agrimind-server/pom.xml compile -DskipTests`
预期: BUILD SUCCESS

- [ ] **Step 3: 提交**

```bash
git add agrimind-server/src/main/java/com/agrimind/admin/dto/UserQuery.java
git commit -m "feat(admin): 新增 UserQuery 查询 DTO"
```

---

### Task 2: AdminService 改造 listUsers 为分页条件查询

**Files:**
- Modify: `agrimind-server/src/main/java/com/agrimind/admin/service/AdminService.java`

- [ ] **Step 1: 替换 listUsers 方法**

将原:
```java
/** 所有用户列表 */
public List<UserVO> listUsers() {
    List<User> users = userMapper.selectList(
            new LambdaQueryWrapper<User>().orderByDesc(User::getCreateTime));
    return users.stream()
            .map(u -> new UserVO(u.getId(), u.getUsername(), u.getNickname(),
                    u.getPhone(), u.getAvatar(), u.getRole(), u.getCreateTime()))
            .toList();
}
```

替换为:
```java
/**
 * 用户分页条件查询(管理后台)
 *
 * @param q 查询条件
 * @return 分页结果
 */
public Page<UserVO> listUsers(UserQuery q) {
    Page<User> page = new Page<>(
            q.getPageNum() == null ? 1L : q.getPageNum(),
            q.getPageSize() == null ? 20L : q.getPageSize());
    LambdaQueryWrapper<User> w = new LambdaQueryWrapper<>();

    // 关键字:模糊匹配 username/nickname,纯数字按 id 精确匹配
    if (q.getKeyword() != null && !q.getKeyword().isBlank()) {
        String kw = q.getKeyword().trim();
        if (kw.matches("\\d+")) {
            w.eq(User::getId, Long.parseLong(kw));
        } else {
            w.and(w2 -> w2.like(User::getUsername, kw)
                    .or().like(User::getNickname, kw));
        }
    }
    // 角色精确
    if (q.getRole() != null && !q.getRole().isBlank()) {
        w.eq(User::getRole, q.getRole().trim());
    }
    // 创建时间范围
    if (q.getStartTime() != null) w.ge(User::getCreateTime, q.getStartTime());
    if (q.getEndTime() != null) w.le(User::getCreateTime, q.getEndTime());

    w.orderByDesc(User::getCreateTime);
    Page<User> userPage = userMapper.selectPage(page, w);
    // 转换为 UserVO
    Page<UserVO> voPage = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
    voPage.setRecords(userPage.getRecords().stream()
            .map(u -> new UserVO(u.getId(), u.getUsername(), u.getNickname(),
                    u.getPhone(), u.getAvatar(), u.getRole(), u.getCreateTime()))
            .toList());
    return voPage;
}
```

- [ ] **Step 2: 引入新 import**

将顶部 import 区域追加(若已存在跳过):
```java
import com.agrimind.admin.dto.UserQuery;
```

- [ ] **Step 3: 验证编译**

运行: `mvn -f agrimind-server/pom.xml compile -DskipTests`
预期: BUILD SUCCESS

- [ ] **Step 4: 提交**

```bash
git add agrimind-server/src/main/java/com/agrimind/admin/service/AdminService.java
git commit -m "feat(admin): listUsers 支持 UserQuery 条件 + 分页"
```

---

### Task 3: AdminController 改造 users 接口

**Files:**
- Modify: `agrimind-server/src/main/java/com/agrimind/admin/controller/AdminController.java`

- [ ] **Step 1: 引入依赖**

将顶部 import 区域追加:
```java
import com.agrimind.admin.dto.UserQuery;
```

- [ ] **Step 2: 替换 listUsers 方法**

将原:
```java
@Operation(summary = "用户列表(管理员)")
@GetMapping("/users")
public Result<List<UserVO>> listUsers() {
    requireAdmin();
    return Result.success(adminService.listUsers());
}
```

替换为:
```java
@Operation(summary = "用户分页条件查询(管理员)")
@GetMapping("/users")
public Result<Page<UserVO>> listUsers(UserQuery q) {
    requireAdmin();
    return Result.success(adminService.listUsers(q));
}
```

- [ ] **Step 3: 验证编译**

运行: `mvn -f agrimind-server/pom.xml compile -DskipTests`
预期: BUILD SUCCESS

- [ ] **Step 4: 重启后端 + Swagger 自测**

- 启动: `mvn -f agrimind-server/pom.xml spring-boot:run`
- 访问 `http://localhost:8080/swagger-ui.html` → `GET /api/admin/users`
- 默认(无参)应返回 `Page<UserVO>`,records 包含全部用户
- 带参 `?keyword=ad&role=admin&pageNum=1&pageSize=10` 应返回分页结果
- 带参 `?keyword=1&pageNum=1&pageSize=10` 应返回 id=1 的用户

- [ ] **Step 5: 提交**

```bash
git add agrimind-server/src/main/java/com/agrimind/admin/controller/AdminController.java
git commit -m "feat(admin): 用户列表接口支持分页条件查询"
```

---

### Task 4: 前端 api 改造

**Files:**
- Modify: `agrimind-web/src/api/admin.js`

- [ ] **Step 1: 改造 listUsers**

将:
```js
/** 用户列表(所有) */
export const listUsers = () => request.get('/admin/users')
```

改为:
```js
/** 用户分页条件查询(所有) */
export const listUsers = (params) => request.get('/admin/users', { params })
```

- [ ] **Step 2: 提交**

```bash
git add agrimind-web/src/api/admin.js
git commit -m "feat(web): listUsers 支持传查询参数"
```

---

### Task 5: AdminPanel.vue 用户管理 tab 加搜索 + 分页

**Files:**
- Modify: `agrimind-web/src/views/admin/AdminPanel.vue`

- [ ] **Step 1: 修改 tab 标签计数**

将:
```html
<span class="tab-count">{{ users.length }}</span>
```

改为:
```html
<span class="tab-count">{{ totalUsers }}</span>
```

- [ ] **Step 2: 修改注册用户统计卡**

将:
```html
<div class="stat-num">{{ users.length }}</div>
<div class="stat-label">注册用户</div>
```

改为:
```html
<div class="stat-num">{{ totalUsers }}</div>
<div class="stat-label">注册用户</div>
```

- [ ] **Step 3: 替换 users tab 的 filter-bar**

将 users tab 的 `<div class="filter-bar">` 整块替换为(对标 farms/records tab 风格,保持一致):
```html
          <div class="filter-bar">
            <el-input
              v-model="userFilter.keyword"
              placeholder="按 UID / 用户名 / 昵称 搜索"
              clearable
              :prefix-icon="Search"
              style="width: 240px"
              @keyup.enter="onQueryUsers"
            />
            <el-select
              v-model="userFilter.role"
              placeholder="角色"
              clearable
              style="width: 140px"
              @change="onQueryUsers"
            >
              <el-option label="超级管理员" value="super_admin" />
              <el-option label="运营管理员" value="admin" />
              <el-option label="普通用户" value="user" />
            </el-select>
            <el-date-picker
              v-model="userTimeRange"
              type="datetimerange"
              range-separator="至"
              start-placeholder="注册开始"
              end-placeholder="注册结束"
              value-format="YYYY-MM-DD HH:mm:ss"
              style="width: 360px"
            />
            <el-button type="primary" :icon="Search" @click="onQueryUsers">查询</el-button>
            <el-button :icon="RefreshCw" @click="onResetUsers">重置</el-button>
            <span class="filter-hint">共 {{ totalUsers }} 个用户</span>
            <div v-if="userStore.isSuperAdmin" class="batch-bar">
              <el-button
                type="danger"
                :icon="Trash2"
                :disabled="!selectedUserIds.length"
                @click="handleBatchDeleteUsers"
              >
                批量删除 ({{ selectedUserIds.length }})
              </el-button>
            </div>
          </div>
```

- [ ] **Step 4: 替换表格数据源 + 添加分页条**

将 users tab 的 el-table `:data="filteredUsers"` 改为 `:data="users"`,然后在 `</el-table>` 后、`<div v-if="!filteredUsers.length && !loadingUsers" class="empty-cell">` 处,整段替换为空状态 + 分页条:

```html
            <div v-if="!users.length && !loadingUsers" class="empty-cell">
              暂无用户数据
            </div>
            <div v-if="users.length || totalUsers > 0" class="pagination-bar">
              <el-pagination
                v-model:current-page="userFilter.pageNum"
                v-model:page-size="userFilter.pageSize"
                :page-sizes="[10, 20, 50, 100]"
                :total="totalUsers"
                layout="total, sizes, prev, pager, next, jumper"
                background
                @size-change="onQueryUsers"
                @current-change="onQueryUsers"
              />
            </div>
```

- [ ] **Step 5: script 改造 — 替换 userFilter/filteredUsers,增加 totalUsers 与方法**

将原:
```js
// 用户搜索
const userFilter = ref('')
const filteredUsers = computed(() => {
  const kw = userFilter.value.trim().toLowerCase()
  if (!kw) return users.value
  if (/^\d+$/.test(kw)) {
    return users.value.filter(u => String(u.id) === kw)
  }
  return users.value.filter(u =>
    (u.username || '').toLowerCase().includes(kw) ||
    (u.nickname || '').toLowerCase().includes(kw)
  )
})
```

替换为:
```js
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
```

将原 `fetchUsers`:
```js
const fetchUsers = async () => {
  loadingUsers.value = true
  try {
    const { data } = await listUsers()
    users.value = data
  } catch (e) {} finally {
    loadingUsers.value = false
  }
}
```

替换为:
```js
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
```

- [ ] **Step 6: 检查 import — RefreshCw / Search / Trash2 已在 import 中**

确认 `<script setup>` 顶部的 lucide-vue-next import 已包含 `RefreshCw`, `Search`, `Trash2`(均已在 farms/records tab 使用)。

- [ ] **Step 7: 清理不再使用的 computed(`filteredUsers` 全局替换)**

由于 `:data="filteredUsers"` 已改为 `:data="users"`,且 `filteredUsers` computed 已被删除,需要确认无残留引用。

- [ ] **Step 8: 前端构建验证**

```bash
cd agrimind-web
npm run build
```

预期: 无编译错误

- [ ] **Step 9: 提交**

```bash
git add agrimind-web/src/views/admin/AdminPanel.vue
git commit -m "feat(web): 用户管理 tab 加多条件搜索 + 分页 + 页码跳转 (与操作日志/农场/记录保持一致)"
```

---

### Task 6: 端到端验证

**Files:** 无新增

- [ ] **Step 1: 启动后端**

```bash
mvn -f agrimind-server/pom.xml spring-boot:run
```

- [ ] **Step 2: 启动前端**

```bash
cd agrimind-web
npm run dev
```

- [ ] **Step 3: 验证基础加载**

- 用 super_admin/admin 登录 → 「管理后台」→ 「用户管理」
- 默认加载,看到表格 + 顶部"共 N 个用户" + 底部分页条
- tab 标签的 count 与"注册用户"统计卡显示 `totalUsers`(全量总数,非当前页 length)
- 在 jumper 框输入合法页码 + 回车,应能跳到对应页

- [ ] **Step 4: 验证关键字搜索**

- 在关键字框输入部分用户名/昵称 → 「查询」→ 列表应只剩 username/nickname 包含关键字的用户
- 在关键字框输入纯数字 UID(已存在)→ 「查询」→ 列表应只剩该 ID 的用户
- 清空 + 「重置」→ 列表恢复全量

- [ ] **Step 5: 验证角色筛选**

- 「角色」选「超级管理员」→ 「查询」→ 列表只剩 super_admin
- 「角色」选「运营管理员」→ 「查询」→ 列表只剩 admin
- 「角色」选「普通用户」→ 「查询」→ 列表只剩 user
- 「角色」清空 → 列表恢复全量

- [ ] **Step 6: 验证时间范围筛选**

- 设置注册时间范围 → 「查询」→ 列表只剩 createTime 在范围内的用户

- [ ] **Step 7: 验证空结果**

- 设置一个不存在关键字 → 「查询」→ 表格显示"暂无用户数据",分页条隐藏,统计为 0

- [ ] **Step 8: 验证角色/删除按钮权限**

- 切换到 admin 账号(非 super_admin)→ 用户管理 tab 应看不到「批量删除」按钮,也不能修改角色
- 切换到 super_admin 账号 → 「批量删除」可见,且能正常处理;超管和当前账号会被跳过并报告

- [ ] **Step 9: 验证与批量删除共存**

- 搜索后,选择部分行,「批量删除」应能正常处理
- 批量删除后自动 refetch,搜索条件保留

- [ ] **Step 10: 验证修改角色/重置密码/删除单用户仍可用**

- 修改角色后 refetch,新角色显示在表格
- 重置密码成功提示
- 单用户删除后 refetch,该用户从列表消失

- [ ] **Step 11: 验证与其它 tab 视觉一致**

- 切换到「农场总览」「种植记录」「操作日志」三个 tab,确认四个 tab 的分页条 UI 一致(`total, sizes, prev, pager, next, jumper` 布局 + 右侧对齐)

---

## 自审检查

### Spec 覆盖
- 搜索条件:keyword(uid 精确 / username 模糊 / nickname 模糊)、role(精确)、startTime/endTime ✓
- 分页:Page 响应 + el-pagination + jumper ✓
- 重置按钮:显式 ✓
- 权限:仅 admin+ 可访问(沿用) ✓
- tab 标签与「注册用户」统计卡从 `users.length` 改为 `totalUsers`(全量总数,非当前页) ✓
- 角色筛选:沿用 el-select 三态(超管/管理员/普通用户 + 清空) ✓
- 数字 ID 优先精确匹配,字符串模糊匹配,符合「按 UID / 用户名 / 昵称 搜索」提示 ✓

### 视觉一致性
- 与 farms/records tab 保持完全相同的 filter-bar 布局(直接 divs + inputs,非 el-form)
- 与 LogList / farms / records 共用同一份 `.pagination-bar` 样式(margin-top: 16px; justify-content: flex-end)
- el-pagination `layout` 全部统一为 `"total, sizes, prev, pager, next, jumper"` ✓
- 共用 `RefreshCw` 图标(从 lucide-vue-next,farms/records tab 已在用) ✓

### 已知风险
1. **MyBatis Plus `LambdaQueryWrapper.and()` 子句** — 用户 keyword 用 `w.and(w2 -> w2.like(...).or().like(...))` 包裹 OR 条件,避免与 role / 时间等 AND 条件冲突。
2. **纯数字 keyword 走 id 精确** — 与原 client 端逻辑保持一致,UX 无变化。
3. **Page<User> → Page<UserVO> 转换** — 服务端 selectPage 返回 User,再 map 成 UserVO,与之前 listUsers 的逻辑保持一致。
4. **filteredUsers 删除的影响** — 删除 computed 后,`:data="filteredUsers"` 同步改为 `:data="users"`,模板中无其它引用,删除安全。
5. **空值处理** — 前端 `buildUserParams` 显式排除空字符串/空值,避免发空参数污染 URL。
6. **接口兼容性** — `GET /api/admin/users` 改为接受 query 参数,旧无参调用仍能返回第 1 页 20 条(默认值),无破坏性。
7. **统计口径** — 顶部「共 N 个」与「注册用户」统计卡显示 `total`(分页前总数),而非当前页 `length`,与 farms/records/logs tab 一致。
