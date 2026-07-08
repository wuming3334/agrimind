# AI 农事智能增强（语音回复 + 农场数据问答 + 农事提醒）- 设计 Spec

> **For agentic workers:** 本 spec 配合实施计划 `2026-07-08-ai-agri-enhance-impl.md` 使用。
> **目标**：让 AI 模块从"通用聊天"升级为"懂用户农场、能说会讲、会主动提醒"。

## 一、目标与价值

| 功能 | 痛点 | 设计要点 |
|------|------|---------|
| 语音回复（TTS） | 田里手脏/戴手套，不能读屏 | 浏览器 SpeechSynthesis, 边流边读 |
| 我的农场问答 | AI 不知道用户种了啥, 只能泛泛而谈 | 拼装用户农场摘要注入 system prompt |
| 农事提醒 | 用户忘了打药/采收 | Dashboard 顶部卡片, 基于 growthCycleDays 推算阶段 |

## 二、架构总览

```
                ┌─────────────────────────────────────┐
                │            Dashboard.vue             │
                │   ┌───────────────────────────────┐ │
                │   │  农事提醒卡片 (今日/本周)      │ │
                │   │  - "番茄 #1 已进入结果期"      │ │
                │   │  - "建议 3 天内追肥一次"        │ │
                │   └───────────────────────────────┘ │
                └─────────────────────────────────────┘

┌────────────────────────────────────────────────────────────┐
│                       Chat 模块                             │
│                                                            │
│  ChatInput → ChatService.sendMessage                       │
│                  │                                         │
│                  ├─ FarmContextBuilder.build(userId)       │
│                  │      ↓                                  │
│                  │   "用户农场摘要 JSON"                     │
│                  │      ↓                                  │
│                  │   注入 system prompt (追加)              │
│                  │      ↓                                  │
│                  │   DashScopeClient.streamChat(多模态)     │
│                  │      ↓                                  │
│                  │   SSE → ChatMessage (流式渲染)           │
│                  │      ↓                                  │
│                  │   用户点击 🔊 → 浏览器 SpeechSynthesis   │
│                  │      边接收边播放 (句子级)               │
└────────────────────────────────────────────────────────────┘
```

## 三、详细设计

### 3.1 语音回复（TTS）

**方案选型**:

| 方案 | 优 | 劣 | 结论 |
|------|----|----|------|
| 浏览器 `SpeechSynthesis` | 免费、零延迟、离线、流式友好 | 中文音色依浏览器 | ✅ **采用** |
| DashScope CosyVoice TTS | 音色稳定、可控 | 需额外 API、按字符计费、延迟 | ❌ |
| 后端 ffmpeg + 本地 TTS | 完全可控 | 安装复杂、模型大 | ❌ |

**实现**:

1. `ChatMessage.vue` 新增 🔊 按钮(AI 消息右上)
2. 点击后调用 `speechSynthesis.speak(new SpeechSynthesisUtterance(text))`
3. 关键: **句子级队列播放**
   - 流式接收 SSE 时, 用 `text.split(/[。!?\n]+/)` 切句
   - 已完成句子立即入队朗读
   - `onend` 事件触发下一句
4. 文案长度限制 2000 字, 超过提示"内容过长, 仅朗读前 2000 字"
5. lang: `zh-CN`, rate: 1.0, pitch: 1.0
6. 切换会话/刷新页面 → 停止当前朗读

**UI**:
- 未播放: `<Volume2 />` 灰色
- 播放中: `<VolumeX />` 蓝色, 闪烁呼吸动画
- hover 显示 tooltip "朗读"

### 3.2 我的农场问答 (RAG-lite)

**原理**: 用户提问时, 实时从 `farm` / `crop` / `planting_record` 拉取该用户所有记录, 拼成结构化摘要注入 system prompt。

**为什么不做向量库**:
- 每用户记录数 ≤ 100 (实际更低)
- 全文 ≈ 5KB, 远低于 GPT 4K context 限制
- 实时性 100% (无索引同步问题)
- 维护成本 0

**新组件**: `com.agrimind.ai.context.FarmContextBuilder`

```java
@Service
@RequiredArgsConstructor
public class FarmContextBuilder {
    private final FarmMapper farmMapper;
    private final CropMapper cropMapper;
    private final PlantingRecordMapper recordMapper;

    public String buildSummary(Long userId) {
        List<Farm> farms = farmMapper.selectList(
            new LambdaQueryWrapper<Farm>().eq(Farm::getUserId, userId));
        // ...聚合 farms + crops + active records
        return """
            【用户农场数据】
            - 农场: %d 个, 总面积 %.1f 亩
            - 在种作物: %s
            - 近期种植记录 (近 30 天):
              %s
            注: 当用户问及"我的农场/我的番茄"时, 优先基于以上数据回答。
                数据中没有的不要编造, 引导用户补充。
            """.formatted(...);
    }
}
```

**注入位置**: `ChatService.sendMessage()` 第 2 步, 把农场摘要 **追加**到现有 `SYSTEM_PROMPT` 之后(不替换, 保留角色提示)。

**示例对话**:
- 用户: "我家番茄该浇水了吗?"
- AI 看到 prompt: "在种作物: 番茄(3 号棚, 4/15 种植, 当前苗期)"
- AI 回答: "您 4/15 种植的番茄当前处于苗期, 土壤湿度建议..."

### 3.3 农事提醒卡片

**数据查询**: `recordMapper.selectActiveWithCrop(userId, today)` — 返回该用户所有 **未收获** 的种植记录, JOIN crop 取出生长周期。

**阶段划分** (`growthCycleDays`):

| 阶段 | 占比 | 建议 |
|------|------|------|
| 苗期 | 0~25% | "出苗 12 天, 建议间苗, 保持土壤湿润" |
| 生长期 | 25~60% | "进入营养生长, 追施氮肥, 注意除草" |
| 结果期 | 60~85% | "进入生殖生长, 增施磷钾肥, 防治病虫害" |
| 采收期 | 85~100% | "即将成熟, 准备采收, 关注天气" |
| 已逾期 | > 100% | "⚠️ 已超过生长周期, 请尽快采收" |

**API**: `GET /api/farm/reminders` → 返回 `[{farmName, cropName, days, phase, advice}]`

**前端**:
- Dashboard.vue 顶部新增 `<ReminderCard />`
- 卡片: 蓝色边框, 最多显示 5 条, 超出"查看全部"
- 接入 Dashboard 时已加载, 不增加额外跳转
- 空数据时隐藏整个卡片

## 四、接口 / 数据变更

### 4.1 后端新接口

| 接口 | 用途 |
|------|------|
| `GET /api/farm/reminders` | 农事提醒列表 |

### 4.2 新增/修改文件

**后端**:
- 新增 `com.agrimind.ai.context.FarmContextBuilder` (注入 user 农场摘要)
- 修改 `com.agrimind.ai.service.ChatService` (发送消息前调用 builder)
- 新增 `com.agrimind.farm.service.ReminderService` (农事提醒聚合)
- 新增 `com.agrimind.farm.controller.ReminderController`
- 新增 `com.agrimind.farm.dto.ReminderVO`
- 新增 `com.agrimind.farm.mapper.PlantingRecordMapper` 自定义 SQL (join crop)

**前端**:
- 修改 `ChatMessage.vue` (新增朗读按钮 + TTS 队列)
- 修改 `Chat.vue` (传递朗读所需的完整内容)
- 修改 `Dashboard.vue` (新增 ReminderCard)
- 新增 `src/components/ReminderCard.vue`
- 新增 `src/api/farm.js` 增 `getReminders()`

### 4.3 数据库
**无 schema 变更** — 完全基于现有 farm/crop/planting_record 表计算。

## 五、配置 / 第三方

- **TTS**: 浏览器 `window.speechSynthesis`, 零配置
- **大模型**: 沿用现有 DashScope (qwen-plus / qwen-vl-plus / qwen3.5-omni-flash)
- **调度**: 不需要定时任务 — 农事提醒在用户登录访问 Dashboard 时实时计算

## 六、边界与降级

| 场景 | 降级策略 |
|------|---------|
| 浏览器无 SpeechSynthesis | 朗读按钮隐藏 (FF/部分移动端) |
| 用户无农场数据 | 农场问答部分降级为通用 AI, system prompt 注入"用户暂无农场数据" |
| DashScope 调用失败 | 已有 FallbackChatService 兜底(见 2026-07-07 fallback 设计) |
| 种植记录为空 | ReminderCard 整个隐藏, 不显示空态 |
| 历史会话消息朗读 | 兼容: 拼接 `content + 附件转写`, 限制 2000 字 |

## 七、验收标准

### 7.1 语音回复
- [ ] AI 消息右上角出现 🔊 按钮
- [ ] 点击后浏览器开始朗读中文
- [ ] 播放中按钮变红/动画
- [ ] 流式接收时句子陆续朗读
- [ ] 切换会话立即停止上一段朗读
- [ ] 无 TTS 支持的浏览器按钮隐藏

### 7.2 我的农场问答
- [ ] 登录用户提问"我家番茄..." 后, 后端日志可见农场摘要注入
- [ ] AI 回答包含具体农场名/作物名/种植日期
- [ ] 无农场数据时 AI 礼貌说明"您还没添加农场"
- [ ] 多模态(图片+语音)消息同样注入农场摘要

### 7.3 农事提醒
- [ ] Dashboard 顶部出现提醒卡片
- [ ] 显示该用户所有在种作物的当前阶段
- [ ] 阶段建议符合农时常识
- [ ] 无种植记录时卡片隐藏
- [ ] API 返回结构与前端渲染一致

### 7.4 集成验证
- [ ] 三功能同时启用, 无功能冲突
- [ ] 后端日志清晰显示农场摘要注入点
- [ ] Chrome DevTools 验证 UI 与数据流
- [ ] 编译通过, 启动无错

## 八、风险与权衡

1. **system prompt 变长**: 农场摘要约 500-1000 tokens, 加现有 system 约 1500 tokens, 在 qwen-plus 8K context 内完全 OK, 但**单次提问**始终注入, 没有缓存。后续可优化为"用户开启'我的农场'上下文时注入"。

2. **TTS 句子切分**: 中文标点 `。!?` + 句号。, 实际中 `。` 是稳定切分点, 长句朗读体验可接受。

3. **农事建议的"正确性"**: 阶段划分基于粗粒度的生长周期百分比, 不精确到具体作物 (番茄 vs 黄瓜的苗期管理不同)。后续可接入 RAG 知识库 / 接入每种作物的标准农事日历表。
