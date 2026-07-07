# AI 聊天 微信风格时间显示 设计

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 AI 聊天页面的每条消息右侧小字时间戳,改成微信风格的「居中时间分隔线」+「智能时间格式化」+「按间隔分组」,消息气泡内不再显示时间。

**背景:**
- 当前 `ChatMessage.vue` 第 10 行,每条消息都在名称旁显示 `YYYY-MM-DD HH:mm` 时间戳,信息冗余、视觉杂乱。
- 微信的成熟做法是:消息分组、时间居中分隔、智能格式化(刚刚 / HH:mm / 昨天 HH:mm / 星期X HH:mm / YYYY/MM/DD HH:mm)。
- 该特性是**纯前端**改造,后端 `ChatMessage.createTime` 字段已存在,无需改 API。

**Architecture:**
- 工具层:在 `format.js` 新增 `formatChatTime(val)`,实现智能时间格式化。
- 组件层:抽离 `TimeDivider.vue` 居中时间分隔线组件,保持单一职责。
- 视图层:在 `Chat.vue` 中计算 `timeGroups` 标记每条消息是否需要展示分隔线;在消息列表中按顺序渲染 `<TimeDivider>` 与 `<ChatMessage>`。
- 消息组件:`ChatMessage.vue` 移除内联时间戳(`<span class="time">`),只保留角色名。

**Tech Stack:**
- 前端:Vue 3.4 + Vite 5.4 + dayjs(沿用)
- 后端:无改动

---

## 文件结构

### 前端 (Vue)

**新增:**
- `agrimind-web/src/components/TimeDivider.vue` — 居中时间分隔线组件
- `agrimind-web/src/utils/format.js` — 新增 `formatChatTime(val)` 工具(修改既有文件)

**修改:**
- `agrimind-web/src/views/chat/Chat.vue` — 计算 `timeGroups`,渲染时穿插 `TimeDivider`
- `agrimind-web/src/components/ChatMessage.vue` — 移除内联时间戳

---

## 数据契约

### formatChatTime(val) 返回值

| 条件 | 显示格式 | 示例 |
|---|---|---|
| `!val` 或非法 | '' | '' |
| 距 now < 60s | 刚刚 | 刚刚 |
| 距 now < 24h 且同一天 | HH:mm | 14:30 |
| 距 now < 48h 且为昨天 | 昨天 HH:mm | 昨天 14:30 |
| 距 now < 7d 且在本周 | 星期X HH:mm | 星期三 14:30 |
| 其它 | YYYY/MM/DD HH:mm | 2026/07/04 14:30 |

### Chat.vue 计算属性 `messageGroups`

```ts
type MessageItem =
  | { type: 'divider'; text: string }
  | { type: 'message'; index: number; msg: ChatMessage }
```

构造规则(按 `chatStore.messages` 顺序遍历):
1. `i === 0` → 上一条不存在,显示分隔线
2. `prev.createTime` 与 `cur.createTime` 跨天(凌晨 0:00 边界)→ 显示分隔线
3. `cur.createTime - prev.createTime > 5 * 60 * 1000`(5 分钟)→ 显示分隔线
4. 其它情况不显示分隔线

### ChatMessage 接受的 props(无变化,只忽略 time)
- `role`, `content`, `streaming`, `phase`, `userAvatar` 仍保留
- `time` 保留 props 定义但**不再渲染**(为兼容旧调用,后续可移除)

---

## 任务列表

### Task 1: 新增 formatChatTime 工具函数

**Files:**
- Modify: `agrimind-web/src/utils/format.js`

- [ ] **Step 1: 在 fmtDateTime 之后追加 formatChatTime**

在 `fmtDateTime` 函数后追加:

```js
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import weekday from 'dayjs/plugin/weekday'

dayjs.locale('zh-cn')
dayjs.extend(weekday)

/** 微信风格聊天时间格式化 */
export const formatChatTime = (val) => {
  if (!val) return ''
  const d = dayjs(val)
  if (!d.isValid()) return ''
  const now = dayjs()
  const diffSec = now.diff(d, 'second')
  if (diffSec < 60) return '刚刚'
  if (diffSec < 60 * 60 * 24 && d.isSame(now, 'day')) {
    return d.format('HH:mm')
  }
  if (diffSec < 60 * 60 * 48 && d.isSame(now.subtract(1, 'day'), 'day')) {
    return `昨天 ${d.format('HH:mm')}`
  }
  if (diffSec < 60 * 60 * 24 * 7 && d.isSame(now, 'week')) {
    const w = d.weekday() // 0=周日 … 6=周六
    const names = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
    return `${names[w]} ${d.format('HH:mm')}`
  }
  return d.format('YYYY/MM/DD HH:mm')
}
```

- [ ] **Step 2: 验证 dayjs 中文 locale 已存在**

`dayjs/locale/zh-cn` 与 `weekday` 是 dayjs 自带插件,无需新增 npm 包。

- [ ] **Step 3: 提交**

```bash
git add agrimind-web/src/utils/format.js
git commit -m "feat(web): 新增 formatChatTime 微信风格时间格式化工具"
```

---

### Task 2: 新增 TimeDivider 组件

**Files:**
- Create: `agrimind-web/src/components/TimeDivider.vue`

- [ ] **Step 1: 编写组件**

```vue
<template>
  <div class="time-divider">
    <span class="time-divider__text">{{ text }}</span>
  </div>
</template>

<script setup>
defineProps({
  text: { type: String, required: true }
})
</script>

<style scoped lang="scss">
.time-divider {
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 8px 0;
  pointer-events: none;

  &__text {
    background: rgba(58, 46, 31, 0.06);
    color: var(--agri-stone);
    font-size: 11px;
    line-height: 1;
    padding: 4px 10px;
    border-radius: var(--agri-radius-pill);
    letter-spacing: 0.2px;
  }
}
</style>
```

- [ ] **Step 2: 提交**

```bash
git add agrimind-web/src/components/TimeDivider.vue
git commit -m "feat(web): 新增 TimeDivider 居中时间分隔线组件"
```

---

### Task 3: 改造 ChatMessage.vue 移除内联时间

**Files:**
- Modify: `agrimind-web/src/components/ChatMessage.vue`

- [ ] **Step 1: 移除 meta 中的 time span**

将:
```html
<div class="meta">
  <span class="name">{{ role === 'user' ? '我' : 'AgriMind 助手' }}</span>
  <span v-if="time" class="time">{{ fmtDateTime(time) }}</span>
</div>
```

改为:
```html
<div class="meta">
  <span class="name">{{ role === 'user' ? '我' : 'AgriMind 助手' }}</span>
</div>
```

- [ ] **Step 2: 移除不再使用的 import / props**

移除:
```js
import { fmtDateTime } from '@/utils/format'
```

`time` prop 可以保留(向后兼容),但**必须从模板删除引用**。

- [ ] **Step 3: 提交**

```bash
git add agrimind-web/src/components/ChatMessage.vue
git commit -m "feat(web): ChatMessage 移除内联时间(由 TimeDivider 接管)"
```

---

### Task 4: 改造 Chat.vue 计算 timeGroups 并渲染

**Files:**
- Modify: `agrimind-web/src/views/chat/Chat.vue`

- [ ] **Step 1: 引入 TimeDivider 与 formatChatTime**

顶部 import 区追加:
```js
import TimeDivider from '@/components/TimeDivider.vue'
import { formatChatTime } from '@/utils/format'
```

- [ ] **Step 2: 替换消息列表的 v-for**

将:
```html
<ChatMessage
  v-for="(m, i) in chatStore.messages"
  :key="i"
  :role="m.role"
  :content="m.content"
  :time="m.createTime"
  :streaming="m.streaming"
  :phase="m.phase"
  :user-avatar="userStore.avatar"
/>
```

改为:
```html
<template v-for="(item, i) in messageGroups" :key="i">
  <TimeDivider
    v-if="item.type === 'divider'"
    :text="item.text"
  />
  <ChatMessage
    v-else
    :role="item.msg.role"
    :content="item.msg.content"
    :time="item.msg.createTime"
    :streaming="item.msg.streaming"
    :phase="item.msg.phase"
    :user-avatar="userStore.avatar"
  />
</template>
```

- [ ] **Step 3: 添加 messageGroups computed**

在 script setup 顶部(`scrollToBottom` 之前)追加:

```js
const GAP_MS = 5 * 60 * 1000

const messageGroups = computed(() => {
  const list = chatStore.messages
  const out = []
  for (let i = 0; i < list.length; i++) {
    const m = list[i]
    const prev = i > 0 ? list[i - 1] : null
    const need = !prev ||
      dayjs(m.createTime).diff(dayjs(prev.createTime)) > GAP_MS ||
      !dayjs(m.createTime).isSame(prev.createTime, 'day')
    if (need) {
      out.push({ type: 'divider', text: formatChatTime(m.createTime) })
    }
    out.push({ type: 'message', index: i, msg: m })
  }
  return out
})
```

- [ ] **Step 4: 引入 dayjs**

顶部 import 区追加:
```js
import dayjs from 'dayjs'
```

- [ ] **Step 5: 提交**

```bash
git add agrimind-web/src/views/chat/Chat.vue
git commit -m "feat(web): Chat 时间分组渲染 TimeDivider"
```

---

### Task 5: 端到端验证

**Files:** 无新增

- [ ] **Step 1: 启动前端**

```bash
cd agrimind-web
npm run dev
```

- [ ] **Step 2: 用 Chrome DevTools MCP 打开聊天页**

```js
browser_navigate http://localhost:5173/chat
```

登录任意账号 → 进入 AI 聊天页。

- [ ] **Step 3: 创建会话 + 发送多条消息**

- 发送问题 1,等待 AI 回复完成
- 立即发送问题 2(间隔 < 5 分钟),等待 AI 回复
- 等待约 5 分钟(或手动构造跨天数据)后再发送问题 3
- 期望:
  - 问题 1 上方有 1 个分隔线(刚刚 / HH:mm)
  - 问题 2、3 紧贴上一条,中间无分隔线
  - 问题 3 上方有 1 个新分隔线
  - 每条消息气泡内**无时间戳**

- [ ] **Step 4: 切换历史会话**

- 点击左侧会话,加载历史消息
- 期望:历史消息按时间分组,跨天 / 长间隔处出现分隔线

- [ ] **Step 5: 验证智能格式化**

构造或筛选历史会话,核对:
- 今天的对话显示 `HH:mm` 或 `刚刚`
- 昨天的对话显示 `昨天 HH:mm`
- 本周早些时候显示 `星期X HH:mm`
- 更早显示 `YYYY/MM/DD HH:mm`

- [ ] **Step 6: 截图归档**

```js
browser_take_screenshot --filename chat-wechat-time.png
```

保存到 `screenshots/chat-wechat-time.png`,目视确认分隔线居中、灰底圆角药丸、文字与背景对比度合适。

- [ ] **Step 7: 构建验证**

```bash
cd agrimind-web
npm run build
```

预期: 无编译错误。

---

## 自审检查

### Spec 覆盖
- 智能格式化(刚刚 / HH:mm / 昨天 / 星期X / YYYY/MM/DD) ✓
- 居中分隔线(灰底圆角药丸) ✓
- 分组规则(首条 / 跨天 / >5min) ✓
- 不再在消息气泡内显示时间 ✓
- 纯前端改造,后端 API 无变化 ✓

### 视觉一致性
- 时间分隔线颜色用 `--agri-stone` 文字 + `rgba(58,46,31,0.06)` 背景,与现有聊天气泡风格一致 ✓
- 字号 11px 与 ChatMessage 原本的内联时间一致 ✓
- `margin: 8px 0` 与消息间 `gap: 8px` 视觉协调 ✓

### 已知风险
1. **dayjs `isSame(..., 'day')` 跨时区** — 后端返回 ISO 字符串(本地时区),dayjs 默认本地时区解析,`isSame('day')` 按本地日历日比较,与微信一致。如未来切换为 UTC 存储,需在 dayjs 解析时显式 `dayjs(val).utcOffset('+08:00')`。
2. **滚动到底部** — `messageGroups` 长度变化时,`watch(chatStore.messages.length)` 已能触发 `scrollToBottom`;但分组结构改变时若 `messageGroups.length` 未变(如同时更新两条消息的 createTime 边界),滚动行为不变,无影响。
3. **空消息列表** — `messageGroups` 在 `chatStore.messages = []` 时返回 `[]`,不渲染任何节点,无空分隔线。
4. **后端字段** — `createTime` 字段在 `ChatMessage` 实体中已存在,后端 `ChatService` 已返回该字段,无需后端改动。
5. **TypeScript 提示** — `messageGroups` 用 `computed` 返回 plain object 数组,Vue 模板能正确推断类型,无需额外类型标注。
