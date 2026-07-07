# 管理后台用户管理 搜索 + 分页 实施计划

> Spec: `docs/superpowers/specs/2026-07-07-admin-user-search-pagination-design.md`

## 目标
在「管理后台」→「用户管理」tab 加与「操作日志」「农场总览」「种植记录总览」完全一致的多条件搜索 + 分页条(支持页码跳转),保持四个 tab 体验统一。

## 任务总览

| # | 任务 | 文件 | 依赖 |
|---|---|---|---|
| 1 | 后端:创建 UserQuery DTO | `agrimind-server/src/main/java/com/agrimind/admin/dto/UserQuery.java` (新增) | - |
| 2 | 后端:AdminService.listUsers 改造 | `agrimind-server/src/main/java/com/agrimind/admin/service/AdminService.java` (改) | 1 |
| 3 | 后端:AdminController.listUsers 改造 | `agrimind-server/src/main/java/com/agrimind/admin/controller/AdminController.java` (改) | 2 |
| 4 | 前端:admin.js listUsers 接受 params | `agrimind-web/src/api/admin.js` (改) | 3 |
| 5 | 前端:AdminPanel.vue users tab 加搜索+分页 | `agrimind-web/src/views/admin/AdminPanel.vue` (改) | 4 |
| 6 | 端到端验证 | - | 5 |

## 任务依赖图

```
1 (UserQuery DTO)
    ↓
2 (AdminService)
    ↓
3 (AdminController)
    ↓
4 (admin.js)
    ↓
5 (AdminPanel.vue)
    ↓
6 (E2E 验证)
```

## 实施模式:Subagent-Driven Development(沿用)

将任务分批下发给 subagent 并行/串行执行,每个 subagent 独立完成编译/提交。

### 批次 A:后端基础设施(可串行,Task 1+2+3)
- 一个 subagent 一次性完成 Task 1、2、3
- 完成后端编译验证,确认无报错

### 批次 B:前端 API(并行,Task 4)
- 一个 subagent 单独完成 Task 4
- 简单改动,可与批次 A 串行(无文件冲突)

### 批次 C:前端 UI(串行,Task 5)
- 一个 subagent 单独完成 Task 5
- 文件较大,需独立 commit

### 批次 D:E2E 验证(主线程,Task 6)
- 主线程完成验证,启动服务并测试

## 验证清单

### 编译验证
- [ ] Task 1: `mvn -f agrimind-server/pom.xml compile -DskipTests` → BUILD SUCCESS
- [ ] Task 2: 同上
- [ ] Task 3: 同上
- [ ] Task 5: `cd agrimind-web && npm run build` → 无编译错误

### 功能验证(E2E)
- [ ] 用户列表默认加载,显示 total
- [ ] 关键字搜索(uid 数字/username 字符串/nickname 字符串)
- [ ] 角色筛选(超管/管理员/普通/清空)
- [ ] 时间范围筛选
- [ ] jumper 跳转
- [ ] 批量删除(仅 super_admin 可见)
- [ ] 修改角色/重置密码/删除单用户仍可用
- [ ] 与农场/记录/日志 tab 视觉一致

## 风险点

1. **`filteredUsers` 删除残留引用** — 需全局搜索确认无其它引用
2. **`Page<User>` → `Page<UserVO>` 转换** — 需保证 records 字段正确传递
3. **数字 keyword 走 id 精确** — 与原 client 逻辑一致,UX 无变化
4. **接口兼容性** — 无参调用仍能返回第 1 页 20 条
