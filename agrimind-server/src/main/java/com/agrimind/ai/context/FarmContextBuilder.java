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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 拼装用户农场摘要, 注入 AI system prompt,
 * 让 AI 回答"我的农场"类问题时基于真实数据。
 *
 * @author AgriMind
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

            sb.append("\n注: 当用户问及“我的农场/我的番茄”等问题时, 请基于以上数据回答。");
            sb.append("数据中没有的信息请明确告知用户, 不要编造。");
            return sb.toString();
        } catch (Exception e) {
            log.warn("[FarmContextBuilder] 构建摘要失败 userId={}", userId, e);
            return "\n\n【用户农场数据】构建失败, 请基于通用农业知识回答。";
        }
    }
}
