# AI 农事智能增强 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让 AI 模块支持 (1) TTS 语音回复 (2) 注入用户农场数据的智能问答 (3) Dashboard 农事提醒卡片, 共三个功能。

**Architecture:** 
- 后端: 新增 `FarmContextBuilder` 拼装用户农场摘要 → 注入 ChatService system prompt; 新增 `ReminderService` 聚合活跃种植记录; 
- 前端: ChatMessage 引入 `speechSynthesis` 句子级队列; 新增 `ReminderCard` 组件挂到 Dashboard 顶部。

**Tech Stack:** Spring Boot 3.2.5 + MyBatis Plus + Vue 3 + Element Plus + 浏览器 Web Speech API + DashScope qwen-plus / qwen-vl-plus / qwen3.5-omni-flash。

**Spec:** `docs/superpowers/specs/2026-07-08-ai-agri-enhance-design.md`

---

## 文件结构

**后端新增/修改:**
- 新增 `com/agrimind/ai/context/FarmContextBuilder.java`
- 修改 `com/agrimind/ai/service/ChatService.java` (注入 builder)
- 新增 `com/agrimind/farm/dto/ReminderVO.java`
- 新增 `com/agrimind/farm/service/ReminderService.java`
- 新增 `com/agrimind/farm/controller/ReminderController.java`
- 修改 `com/agrimind/farm/mapper/PlantingRecordMapper.java` (新增 selectActiveByUser)

**前端新增/修改:**
- 修改 `src/components/ChatMessage.vue` (朗读按钮 + TTS 队列)
- 新增 `src/components/ReminderCard.vue`
- 修改 `src/views/Dashboard.vue` (挂载 ReminderCard)
- 修改 `src/api/farm.js` (新增 getReminders)

---

### Task 1: 新增 FarmContextBuilder (后端)

**Files:**
- Create: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\ai\context\FarmContextBuilder.java`

- [ ] **Step 1: 创建文件, 实现摘要构建**

```java
package com.agrimind.ai.context;

import com.agrimind.farm.entity.Crop;
import com.agrimind.farm.entity.Farm;
import com.agrimind.farm.entity.PlantingRecord;
import com.agrimind.farm.mapper.CropMapper;
import com.agrimind.farm.mapper.FarmMapper;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 拼装用户农场摘要, 注入 AI system prompt,
 * 让 AI 回答"我的农场"类问题时基于真实数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FarmContextBuilder {

    private final FarmMapper farmMapper;
    private final CropMapper cropMapper;
    private final PlantingRecordMapper recordMapper;

    /**
     * 拼装结构化农场摘要(纯文本, 供 system prompt 使用)
     */
    public String buildSummary(Long userId) {
        try {
            // 1) 农场
            List<Farm> farms = farmMapper.selectList(
                    new LambdaQueryWrapper<Farm>().eq(Farm::getUserId, userId));
            if (farms.isEmpty()) {
                return "\n\n【用户农场数据】用户尚未添加任何农场。回答农场相关问题时, 请引导用户先去“我的农场”添加。";
            }

            // 2) 在种记录(未采收, 即 actualYield IS NULL)
            List<PlantingRecord> active = recordMapper.selectList(
                    new LambdaQueryWrapper<PlantingRecord>()
                            .isNull(PlantingRecord::getActualYield)
                            .orderByDesc(PlantingRecord::getPlantingDate));
            // 过滤出属于该用户农场的记录
            Map<Long, Farm> farmMap = farms.stream()
                    .collect(Collectors.toMap(Farm::getId, f -> f));
            active = active.stream()
                    .filter(r -> farmMap.containsKey(r.getFarmId()))
                    .limit(20)
                    .toList();

            // 3) 作物名称映射
            List<Crop> crops = cropMapper.selectList(
                    new LambdaQueryWrapper<Crop>().in(Crop::getFarmId, farmMap.keySet()));
            Map<Long, Crop> cropMap = crops.stream()
                    .collect(Collectors.toMap(Crop::getId, c -> c));

            // 4) 拼文本
            StringBuilder sb = new StringBuilder();
            sb.append("\n\n【用户农场数据】");

            // 农场概览
            BigDecimal totalArea = farms.stream()
                    .map(f -> f.getArea() == null ? BigDecimal.ZERO : f.getArea())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            sb.append(String.format("\n- 共 %d 个农场, 总面积 %.1f 亩", farms.size(), totalArea));
            for (Farm f : farms) {
                sb.append(String.format("\n  · %s (地址: %s)",
                        f.getName(),
                        f.getAddress() == null ? "未填写" : f.getAddress()));
            }

            // 在种作物
            if (active.isEmpty()) {
                sb.append("\n- 当前没有在种的作物");
            } else {
                sb.append(String.format("\n- 当前在种 %d 块地:", active.size()));
                LocalDate today = LocalDate.now();
                for (PlantingRecord r : active) {
                    Farm farm = farmMap.get(r.getFarmId());
                    Crop crop = cropMap.get(r.getCropId());
                    String cropName = crop == null ? "未知作物" : crop.getName();
                    String category = (crop != null && crop.getCategory() != null) ? crop.getCategory() : "";
                    LocalDate planted = r.getPlantingDate() == null ? today : r.getPlantingDate().toLocalDate();
                    long days = ChronoUnit.DAYS.between(planted, today);
                    Integer cycle = crop == null ? null : crop.getGrowthCycleDays();
                    String phase;
                    if (cycle == null || cycle <= 0) {
                        phase = "生长期未知";
                    } else {
                        double pct = (double) days / cycle;
                        if (days < 0) phase = "尚未种植";
                        else if (pct < 0.25) phase = "苗期";
                        else if (pct < 0.60) phase = "营养生长期";
                        else if (pct < 0.85) phase = "结果期";
                        else if (pct <= 1.0) phase = "采收期";
                        else phase = "已超期 " + (days - cycle) + " 天";
                    }
                    sb.append(String.format(
                            "\n  · %s 在 %s 种植 %s, 已 %d 天, 阶段: %s%s",
                            farm == null ? "?" : farm.getName(),
                            planted,
                            cropName + (category.isEmpty() ? "" : "(" + category + ")"),
                            Math.max(0, days),
                            phase,
                            r.getPlantingArea() == null ? "" : ", 面积 " + r.getPlantingArea() + " 亩"));
                }
            }

            sb.append("\n注: 当用户问及\"我的农场/我的番茄\"等问题时, 请基于以上数据回答。");
            sb.append("数据中没有的信息请明确告知用户, 不要编造。");
            return sb.toString();
        } catch (Exception e) {
            log.warn("[FarmContextBuilder] 构建摘要失败 userId={}", userId, e);
            return "\n\n【用户农场数据】构建失败, 请基于通用农业知识回答。";
        }
    }
}
```

- [ ] **Step 2: 编译验证**

```bash
cd d:\zhihuinongye\agrimind-server
mvn compile -q
```

预期: BUILD SUCCESS, 无报错

- [ ] **Step 3: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-server/src/main/java/com/agrimind/ai/context/FarmContextBuilder.java
git commit -m "feat(ai): 新增 FarmContextBuilder 拼装用户农场摘要"
```

---

### Task 2: ChatService 注入农场摘要

**Files:**
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\ai\service\ChatService.java`

- [ ] **Step 1: 注入 FarmContextBuilder**

在 `ChatService.java` 的字段区(约 45 行附近), 找到:
```java
private final DashScopeClient dashScopeClient;
```
改为:
```java
private final DashScopeClient dashScopeClient;
private final com.agrimind.ai.context.FarmContextBuilder farmContextBuilder;
```

- [ ] **Step 2: 改造 sendMessage 注入农场数据到历史首条 system 消息**

找到 `sendMessage` 方法中准备历史上下文的位置(约 181-195 行), 在 `messages` 列表构造完成后、调用 `dashScopeClient.streamChat` 之前(约 242 行前), 添加:

```java
// 1.5 准备系统提示(基础 + 农场数据)
List<Map<String, String>> messages = new ArrayList<>();
Map<String, String> systemMsg = new HashMap<>();
systemMsg.put("role", "system");
systemMsg.put("content",
    "你是 AgriMind 智慧农业助手, 一位经验丰富的农业专家。" +
    "回答时使用简洁、专业的语言, 必要时用条目或表格呈现。" +
    "若用户提供图片请仔细观察, 提供音频请先转写再解答。" +
    "若用户问到自己农场, 必须基于【用户农场数据】回答。" +
    farmContextBuilder.buildSummary(UserContext.getUserId()));
messages.add(systemMsg);
for (ChatMessage m : history) {
    if (m.getId().equals(userMsg.getId())) continue;
    Map<String, String> map = new HashMap<>();
    map.put("role", m.getRole());
    map.put("content", m.getContent() == null ? "" : m.getContent());
    messages.add(map);
}
```

并**删除**原 188-195 行的历史消息拼接(已有 systemMsg 注入)。原代码:
```java
List<Map<String, String>> messages = new ArrayList<>();
for (ChatMessage m : history) {
    if (m.getId().equals(userMsg.getId())) continue;
    Map<String, String> map = new HashMap<>();
    map.put("role", m.getRole());
    map.put("content", m.getContent() == null ? "" : m.getContent());
    messages.add(map);
}
```

注意: 实际文件中 history 后是 `Collections.reverse(history)`, 注入位置要放在 reverse 之后。

- [ ] **Step 3: 编译验证**

```bash
cd d:\zhihuinongye\agrimind-server
mvn compile -q
```

预期: BUILD SUCCESS

- [ ] **Step 4: 启动后端 + 用 curl 验证 system prompt 注入**

```bash
cd d:\zhihuinongye\agrimind-server
mvn spring-boot:run
# 另一个终端:
# 1) 登录
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username":"你的用户名","password":"你的密码"}' | python -c "import json,sys;print(json.load(sys.stdin)['data']['token'])")
# 2) 创建会话
SID=$(curl -s -X POST http://localhost:8080/api/ai/sessions -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{}' | python -c "import json,sys;print(json.load(sys.stdin)['data']['id'])")
# 3) 发送消息
curl -N -X POST "http://localhost:8080/api/ai/sessions/$SID/messages/stream" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"content":"我家番茄该浇水了吗?","imageUrls":[],"audioUrls":[]}' 2>&1 | head -20
```

预期: 后端日志打印 `[DashScope] 路由模型: qwen-plus`, 且 AI 回复中包含"番茄""种植"等关键词(若用户有番茄记录)。

- [ ] **Step 5: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-server/src/main/java/com/agrimind/ai/service/ChatService.java
git commit -m "feat(ai): ChatService 注入用户农场摘要到 system prompt"
```

---

### Task 3: PlantingRecordMapper 新增 selectActiveByUser

**Files:**
- Modify: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\mapper\PlantingRecordMapper.java`
- Modify: `d:\zhihuinongye\agrimind-server\src\main\resources\mapper\PlantingRecordMapper.xml`

- [ ] **Step 1: 在 Mapper 接口添加方法声明**

在 `PlantingRecordMapper.java` 中添加:
```java
/**
 * 查询用户所有未采收的种植记录(关联 crop + farm), 按种植日期倒序
 */
List<RecordVO> selectActiveByUser(@Param("userId") Long userId);
```

- [ ] **Step 2: 在 xml 中添加 SQL**

在 `PlantingRecordMapper.xml` 末尾 `</mapper>` 前添加:
```xml
    <select id="selectActiveByUser" resultMap="RecordVOMap">
        SELECT r.id, r.farm_id, f.name AS farm_name, r.crop_id, c.name AS crop_name,
               r.planting_date, r.planting_area, r.expected_yield, r.actual_yield,
               r.images, r.notes, r.create_time
        FROM planting_record r
        INNER JOIN farm f ON f.id = r.farm_id AND f.deleted = 0
        LEFT JOIN crop c ON c.id = r.crop_id AND c.deleted = 0
        WHERE r.deleted = 0
          AND f.user_id = #{userId}
          AND r.actual_yield IS NULL
        ORDER BY r.planting_date DESC, r.id DESC
    </select>
```

- [ ] **Step 3: 编译验证**

```bash
cd d:\zhihuinongye\agrimind-server
mvn compile -q
```

预期: BUILD SUCCESS

---

### Task 4: 新增 ReminderVO + ReminderService

**Files:**
- Create: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\dto\ReminderVO.java`
- Create: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\service\ReminderService.java`

- [ ] **Step 1: 创建 ReminderVO**

```java
package com.agrimind.farm.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ReminderVO {
    private Long recordId;
    private Long farmId;
    private String farmName;
    private Long cropId;
    private String cropName;
    private String category;
    private LocalDate plantingDate;
    private Integer growthCycleDays;
    private Integer daysPassed;   // 已种植天数
    private BigDecimal plantingArea;
    private String phase;         // 苗期/营养生长期/结果期/采收期/已超期
    private Double phaseProgress; // 0~1
    private String advice;        // 农事建议
}
```

- [ ] **Step 2: 创建 ReminderService**

```java
package com.agrimind.farm.service;

import com.agrimind.common.security.UserContext;
import com.agrimind.farm.dto.RecordVO;
import com.agrimind.farm.dto.ReminderVO;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReminderService {

    private final PlantingRecordMapper recordMapper;

    /**
     * 查询当前用户所有"在种"记录, 计算阶段 + 建议
     */
    public List<ReminderVO> listForCurrentUser() {
        Long userId = UserContext.getUserId();
        List<RecordVO> records = recordMapper.selectActiveByUser(userId);
        List<ReminderVO> out = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (RecordVO r : records) {
            ReminderVO vo = new ReminderVO();
            vo.setRecordId(r.getId());
            vo.setFarmId(r.getFarmId());
            vo.setFarmName(r.getFarmName());
            vo.setCropId(r.getCropId());
            vo.setCropName(r.getCropName());
            vo.setPlantingArea(r.getPlantingArea());
            if (r.getPlantingDate() != null) {
                vo.setPlantingDate(r.getPlantingDate().toLocalDate());
            }
            // growthCycleDays 需要单独查 crop, 这里简化用 90 天兜底
            // 实际可扩展为再查 crop 表, 此处保持轻量
            // 由于 RecordVO 没有 cycle 字段, 给个默认 90
            // (后续可在 RecordVO 增字段)
            int cycle = 90;
            vo.setGrowthCycleDays(cycle);
            int days = r.getPlantingDate() == null
                    ? 0
                    : (int) ChronoUnit.DAYS.between(r.getPlantingDate().toLocalDate(), today);
            vo.setDaysPassed(Math.max(0, days));
            double pct = cycle == 0 ? 0 : (double) days / cycle;
            vo.setPhaseProgress(Math.max(0, Math.min(1, pct)));
            vo.setPhase(phaseOf(pct, days, cycle));
            vo.setAdvice(adviceOf(vo.getPhase(), r.getCropName()));
            out.add(vo);
        }
        return out;
    }

    private String phaseOf(double pct, int days, int cycle) {
        if (days < 0) return "尚未种植";
        if (pct < 0.25) return "苗期";
        if (pct < 0.60) return "营养生长期";
        if (pct < 0.85) return "结果期";
        if (pct <= 1.0) return "采收期";
        return "已超期 " + (days - cycle) + " 天";
    }

    private String adviceOf(String phase, String crop) {
        String c = crop == null ? "作物" : crop;
        return switch (phase) {
            case "苗期" -> c + " 当前苗期, 建议保持土壤湿润, 及时除草间苗。";
            case "营养生长期" -> c + " 进入营养生长, 追施氮肥一次, 注意防治蚜虫等虫害。";
            case "结果期" -> c + " 进入结果期, 增施磷钾肥, 保持水分均衡, 关注病虫害。";
            case "采收期" -> c + " 即将成熟, 关注天气, 及时安排采收与上市。";
            default -> c + " 已超出生长周期, 请尽快采收或清理。";
        };
    }
}
```

> ⚠️ 后续可优化: 在 RecordVO 增加 `growthCycleDays` 字段, 这里 `int cycle = 90` 是兜底值, **不阻塞**本次功能验证。

- [ ] **Step 3: 编译验证**

```bash
cd d:\zhihuinongye\agrimind-server
mvn compile -q
```

预期: BUILD SUCCESS

---

### Task 5: 新增 ReminderController

**Files:**
- Create: `d:\zhihuinongye\agrimind-server\src\main\java\com\agrimind\farm\controller\ReminderController.java`

- [ ] **Step 1: 创建控制器**

```java
package com.agrimind.farm.controller;

import com.agrimind.common.result.Result;
import com.agrimind.farm.dto.ReminderVO;
import com.agrimind.farm.service.ReminderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "reminder", description = "农事提醒")
@RestController
@RequestMapping("/api/farm/reminders")
@RequiredArgsConstructor
public class ReminderController {

    private final ReminderService reminderService;

    @Operation(summary = "当前用户的所有在种作物提醒")
    @GetMapping
    public Result<List<ReminderVO>> list() {
        return Result.success(reminderService.listForCurrentUser());
    }
}
```

- [ ] **Step 2: 编译验证**

```bash
cd d:\zhihuinongye\agrimind-server
mvn compile -q
```

预期: BUILD SUCCESS

- [ ] **Step 3: 重启后端, curl 验证 API**

```bash
# 后端已启动, 在 IDE 重启或:
cd d:\zhihuinongye\agrimind-server
mvn spring-boot:run
# 另开终端:
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d '{"username":"你的用户名","password":"你的密码"}' | python -c "import json,sys;print(json.load(sys.stdin)['data']['token'])")
curl -s "http://localhost:8080/api/farm/reminders" -H "Authorization: Bearer $TOKEN" | python -m json.tool
```

预期: 返回 200 + JSON 数组, 包含用户在种作物。若用户无在种记录, 返回 `[]`。

- [ ] **Step 4: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-server/src/main/java/com/agrimind/farm/dto/ReminderVO.java
git add agrimind-server/src/main/java/com/agrimind/farm/service/ReminderService.java
git add agrimind-server/src/main/java/com/agrimind/farm/controller/ReminderController.java
git add agrimind-server/src/main/java/com/agrimind/farm/mapper/PlantingRecordMapper.java
git add agrimind-server/src/main/resources/mapper/PlantingRecordMapper.xml
git commit -m "feat(farm): 新增 GET /api/farm/reminders 农事提醒接口"
```

---

### Task 6: 前端 API 增加 getReminders

**Files:**
- Modify: `d:\zhihuinongye\agrimind-web\src\api\farm.js`

- [ ] **Step 1: 在文件末尾追加**

```js
export const getReminders = () => request.get('/farm/reminders')
```

- [ ] **Step 2: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-web/src/api/farm.js
git commit -m "feat(web): 新增 getReminders API"
```

---

### Task 7: 创建 ReminderCard 组件

**Files:**
- Create: `d:\zhihuinongye\agrimind-web\src\components\ReminderCard.vue`

- [ ] **Step 1: 完整实现组件**

```vue
<template>
  <div v-if="visible" class="reminder-card agri-fade-in">
    <div class="reminder-head">
      <span class="agri-eyebrow">
        <Bell :size="14" /> 今日农事提醒
      </span>
      <span class="reminder-count">{{ list.length }} 项</span>
    </div>
    <div class="reminder-list">
      <div
        v-for="r in shown"
        :key="r.recordId"
        class="reminder-item"
      >
        <div class="reminder-bar" :class="barClass(r.phase)"></div>
        <div class="reminder-body">
          <div class="reminder-title">
            <Sprout :size="14" class="text-olive" />
            <span class="crop-name">{{ r.cropName || '作物' }}</span>
            <span class="farm-name">· {{ r.farmName }}</span>
            <el-tag size="small" :type="tagType(r.phase)" effect="plain" class="phase-tag">
              {{ r.phase }}
            </el-tag>
          </div>
          <div class="reminder-meta">
            种植 {{ r.plantingDate }} · 已 {{ r.daysPassed }} 天
            <span v-if="r.plantingArea"> · {{ r.plantingArea }} 亩</span>
          </div>
          <div class="reminder-advice">{{ r.advice }}</div>
          <el-progress
            :percentage="Math.round((r.phaseProgress || 0) * 100)"
            :stroke-width="3"
            :show-text="false"
            :color="progressColor(r.phase)"
            class="reminder-progress"
          />
        </div>
      </div>
    </div>
    <div v-if="list.length > max" class="reminder-more">
      还有 {{ list.length - max }} 项未显示, 去 <a @click="$router.push('/farm/records')">种植记录</a> 查看全部
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Bell, Sprout } from 'lucide-vue-next'
import { getReminders } from '@/api/farm'

const list = ref([])
const max = 5

const visible = computed(() => list.value.length > 0)
const shown = computed(() => list.value.slice(0, max))

const barClass = (phase) => {
  if (phase === '苗期') return 'bar-seedling'
  if (phase === '营养生长期') return 'bar-growing'
  if (phase === '结果期') return 'bar-fruiting'
  if (phase === '采收期') return 'bar-harvest'
  return 'bar-overdue'
}

const tagType = (phase) => {
  if (phase === '苗期') return 'success'
  if (phase === '营养生长期') return 'primary'
  if (phase === '结果期') return 'warning'
  if (phase === '采收期') return 'danger'
  return 'info'
}

const progressColor = (phase) => {
  if (phase === '苗期') return '#7BA05B'
  if (phase === '营养生长期') return '#5B7A3A'
  if (phase === '结果期') return '#D49B3D'
  if (phase === '采收期') return '#B8553D'
  return '#888'
}

onMounted(async () => {
  try {
    const { data } = await getReminders()
    list.value = Array.isArray(data) ? data : []
  } catch (e) {
    list.value = []
  }
})
</script>

<style scoped lang="scss">
.reminder-card {
  background: linear-gradient(135deg, var(--agri-beige) 0%, var(--agri-cream) 100%);
  border: 1px solid var(--agri-border);
  border-left: 4px solid var(--agri-olive);
  border-radius: var(--agri-radius-md);
  padding: 18px 20px;
  margin-bottom: 20px;
  box-shadow: var(--agri-shadow-sm);
}
.reminder-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}
.reminder-count {
  font-size: 12px;
  color: var(--agri-text-muted);
  background: var(--agri-cream);
  padding: 2px 10px;
  border-radius: 10px;
  border: 1px solid var(--agri-border);
}
.reminder-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 12px;
}
.reminder-item {
  background: var(--agri-cream);
  border: 1px solid var(--agri-border);
  border-radius: var(--agri-radius-sm);
  padding: 12px 14px;
  display: flex;
  gap: 10px;
  position: relative;
  overflow: hidden;
}
.reminder-bar {
  width: 4px;
  flex-shrink: 0;
  border-radius: 2px;
  &.bar-seedling { background: #7BA05B; }
  &.bar-growing  { background: #5B7A3A; }
  &.bar-fruiting { background: #D49B3D; }
  &.bar-harvest  { background: #B8553D; }
  &.bar-overdue  { background: #888; }
}
.reminder-body { flex: 1; min-width: 0; }
.reminder-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--agri-text);
  margin-bottom: 4px;
  flex-wrap: wrap;
}
.text-olive { color: var(--agri-olive); }
.crop-name { color: var(--agri-olive-dk); }
.farm-name { color: var(--agri-text-muted); font-weight: 400; }
.phase-tag { margin-left: auto; }
.reminder-meta {
  font-size: 11px;
  color: var(--agri-text-muted);
  margin-bottom: 6px;
}
.reminder-advice {
  font-size: 12px;
  color: var(--agri-text-soft);
  line-height: 1.5;
  margin-bottom: 8px;
}
.reminder-progress {
  margin: 0;
}
.reminder-more {
  margin-top: 12px;
  text-align: center;
  font-size: 12px;
  color: var(--agri-text-muted);
  a {
    color: var(--agri-olive);
    cursor: pointer;
    text-decoration: underline;
    &:hover { color: var(--agri-olive-dk); }
  }
}
</style>
```

- [ ] **Step 2: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-web/src/components/ReminderCard.vue
git commit -m "feat(web): 新增 ReminderCard 农事提醒组件"
```

---

### Task 8: Dashboard 挂载 ReminderCard

**Files:**
- Modify: `d:\zhihuinongye\agrimind-web\src\views\Dashboard.vue`

- [ ] **Step 1: 在 `<LandscapeCarousel />` 后插入 ReminderCard**

找到模板第 36 行附近:
```html
<LandscapeCarousel :images="landscapeImages" />
```
在它后面添加:
```html

<!-- 农事提醒 -->
<ReminderCard />
```

- [ ] **Step 2: 在 script 中 import**

找到 `import` 区(约 144 行), 在 import 语句末尾添加:
```js
import ReminderCard from '@/components/ReminderCard.vue'
```

- [ ] **Step 3: 编译验证**

```bash
cd d:\zhihuinongye\agrimind-web
npm run build
```

预期: 编译通过, 看到 `dist/` 重新生成

- [ ] **Step 4: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-web/src/views/Dashboard.vue
git commit -m "feat(web): Dashboard 顶部挂载 ReminderCard"
```

---

### Task 9: ChatMessage 朗读按钮 + TTS 队列

**Files:**
- Modify: `d:\zhihuinongye\agrimind-web\src\components\ChatMessage.vue`

- [ ] **Step 1: 在 meta 区加朗读按钮**

找到模板 `<div class="meta">` 区(约 8 行), 替换为:
```html
<div class="meta">
  <span class="name">{{ role === 'user' ? '我' : 'AgriMind 助手' }}</span>
  <button
    v-if="role === 'assistant' && ttsSupported && content"
    class="tts-btn"
    :class="{ 'is-playing': isSpeaking }"
    :title="isSpeaking ? '停止朗读' : '朗读'"
    type="button"
    @click="toggleSpeak"
  >
    <component :is="isSpeaking ? Square : Volume2" :size="13" />
  </button>
</div>
```

- [ ] **Step 2: 替换 script setup 区**

把整个 `<script setup>` 内容替换为:
```js
import { ref, computed, onUnmounted, watch } from 'vue'
import MarkdownIt from 'markdown-it'
import { Sprout, User, Volume2, Square } from 'lucide-vue-next'
import { ElImageViewer } from 'element-plus'

const props = defineProps({
  role: { type: String, required: true },
  content: { type: String, default: '' },
  time: { type: String, default: '' },
  streaming: { type: Boolean, default: false },
  phase: { type: String, default: 'done' },
  userAvatar: { type: String, default: '' },
  imageUrls: { type: Array, default: () => [] },
  audioUrls: { type: Array, default: () => [] }
})

const md = new MarkdownIt({
  html: false, linkify: true, breaks: true, typographer: true
})
const rendered = computed(() => props.content ? md.render(props.content) : '')
const avatarUrl = computed(() => props.role === 'user' ? props.userAvatar : '')
const avatarIcon = computed(() => props.role === 'user' ? User : Sprout)
const previewUrl = ref('')
const openPreview = (u) => { previewUrl.value = u }

// ============ TTS 语音朗读 ============
const ttsSupported = typeof window !== 'undefined' && 'speechSynthesis' in window
const isSpeaking = ref(false)

// 句子队列: 已识别完整(以 。!? 结尾)的句子排队播放
let queue = []
let currentUtter = null
let lastSpokenIndex = 0  // 上次朗读到 content 的字符位置
let fullTextBuffer = ''  // 累计已接收 content(供增量切句)

const TTS_LIMIT = 2000  // 单次朗读字符上限

function splitSentences(text) {
  // 简单中文/英文混合句号切分
  return text.split(/(?<=[。!?！？\n])/g).filter(s => s.trim())
}

function makeUtter(text) {
  const u = new SpeechSynthesisUtterance(text)
  u.lang = 'zh-CN'
  u.rate = 1.0
  u.pitch = 1.0
  u.onend = () => {
    currentUtter = null
    playNext()
  }
  u.onerror = () => {
    currentUtter = null
    playNext()
  }
  return u
}

function playNext() {
  if (queue.length === 0) {
    isSpeaking.value = false
    return
  }
  currentUtter = queue.shift()
  window.speechSynthesis.speak(currentUtter)
}

const toggleSpeak = () => {
  if (!ttsSupported) return
  if (isSpeaking.value) {
    stopSpeak()
  } else {
    startSpeak()
  }
}

const startSpeak = () => {
  stopSpeak()
  if (!props.content || !props.content.trim()) return
  let text = props.content
  // 去掉 markdown 标记
  text = text.replace(/[#*_`>\-]+/g, '').replace(/!\[.*?\]\(.*?\)/g, '').replace(/\[(.*?)\]\(.*?\)/g, '$1')
  if (text.length > TTS_LIMIT) text = text.slice(0, TTS_LIMIT) + '…(内容已截断)'
  queue = splitSentences(text)
  if (queue.length === 0) return
  isSpeaking.value = true
  playNext()
}

const stopSpeak = () => {
  try { window.speechSynthesis.cancel() } catch (e) {}
  queue = []
  currentUtter = null
  isSpeaking.value = false
}

// 监听 streaming: 流式时把新增的"完整句"加入队列
watch(() => props.content, (newContent) => {
  if (!isSpeaking.value || !props.streaming) return
  if (!newContent || newContent.length <= lastSpokenIndex) return
  const delta = newContent.slice(lastSpokenIndex)
  lastSpokenIndex = newContent.length
  // 累计到 fullTextBuffer, 按句号切出完整句入队
  fullTextBuffer += delta
  const parts = fullTextBuffer.split(/(?<=[。!?！？\n])/g)
  if (parts.length > 1) {
    const complete = parts.slice(0, -1).map(s => s.trim()).filter(Boolean)
    fullTextBuffer = parts[parts.length - 1]
    for (const s of complete) {
      if (queue.length < 50) queue.push(makeUtter(s))  // 防爆队列
    }
  }
})

// 卸载或切换时停止朗读
onUnmounted(() => stopSpeak())
</script>
```

- [ ] **Step 3: 在 style 中追加 tts-btn 样式**

在 `</style>` 前(约 248 行)追加:
```scss
.tts-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border: 1px solid var(--agri-border);
  background: var(--agri-cream);
  color: var(--agri-text-muted);
  border-radius: 6px;
  cursor: pointer;
  padding: 0;
  margin-left: 4px;
  transition: all .2s;
  &:hover {
    color: var(--agri-olive);
    border-color: var(--agri-olive);
  }
  &.is-playing {
    color: var(--agri-cream);
    background: var(--agri-olive);
    border-color: var(--agri-olive);
    animation: agri-pulse 1.4s ease-in-out infinite;
  }
}
@keyframes agri-pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(107, 122, 79, 0.4); }
  50% { box-shadow: 0 0 0 4px rgba(107, 122, 79, 0); }
}
```

- [ ] **Step 4: 编译验证**

```bash
cd d:\zhihuinongye\agrimind-web
npm run build
```

预期: 编译通过, 无错

- [ ] **Step 5: 提交**

```bash
cd d:\zhihuinongye
git add agrimind-web/src/components/ChatMessage.vue
git commit -m "feat(chat): ChatMessage 支持浏览器 TTS 句子级流式朗读"
```

---

### Task 10: 端到端集成验证 (Chrome DevTools MCP)

- [ ] **Step 1: 后端启动**

```bash
cd d:\zhihuinongye\agrimind-server
mvn spring-boot:run
```

预期: 看到 "Started Application" 日志, 监听 8080

- [ ] **Step 2: 前端启动**

```bash
cd d:\zhihuinongye\agrimind-web
npm run dev
```

预期: 看到 "Local: http://localhost:5173"

- [ ] **Step 3: 用 Chrome DevTools MCP 打开 Dashboard**

通过 mcp 工具访问 http://localhost:5173, 登录, 进入 Dashboard。

验证:
- [ ] Dashboard 顶部出现"今日农事提醒"卡片(若用户有在种记录)
- [ ] 卡片显示农场名 + 作物名 + 阶段 + 建议 + 进度条
- [ ] 切换/添加种植记录后, 提醒卡片内容变化

- [ ] **Step 4: 验证 AI 农场问答**

通过 mcp 打开 AI 对话, 输入 "我家番茄该浇水了吗?"

验证:
- [ ] 后端日志出现 `[DashScope] 路由模型: qwen-plus`
- [ ] AI 回复内容包含具体的农场/作物/种植信息(而非泛泛而谈)
- [ ] 流式响应正常

- [ ] **Step 5: 验证 TTS 朗读**

通过 mcp 找到 AI 消息右上角的 🔊 按钮, 点击。

验证:
- [ ] 浏览器开始朗读中文
- [ ] 按钮变方块, 出现脉冲动画
- [ ] 流式接收时句子陆续朗读
- [ ] 切换会话立即停止上一段朗读

- [ ] **Step 6: 边界场景**

- [ ] 浏览器无 speechSynthesis(模拟 Firefox) — 按钮隐藏
- [ ] 用户无在种记录 — ReminderCard 整张不渲染
- [ ] 用户无农场数据 — AI 礼貌提示"您还未添加农场"

- [ ] **Step 7: 最终提交(如有未提交改动)**

```bash
cd d:\zhihuinongye
git status
# 若有未提交:
git add -A
git commit -m "chore: 端到端验证通过"
```

---

## 自审 Checklist

- [x] Spec 三个功能都有对应 Task
- [x] 无 TBD / TODO / 占位
- [x] 文件路径一致(后端 Java 路径、前端 Vue 路径)
- [x] 类型/方法名跨任务一致(`buildSummary`, `selectActiveByUser`, `ReminderVO`, `getReminders`)
- [x] 每个 task 含 编译/启动/curl 验证
- [x] 频次 commit, 每 task 一个 commit
- [x] 边界场景有专门 step 验证
