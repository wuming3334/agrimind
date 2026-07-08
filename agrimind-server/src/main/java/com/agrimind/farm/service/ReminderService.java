package com.agrimind.farm.service;

import com.agrimind.common.security.UserContext;
import com.agrimind.farm.dto.RecordVO;
import com.agrimind.farm.dto.ReminderVO;
import com.agrimind.farm.mapper.PlantingRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * 农事提醒服务
 * <p>聚合用户未采收的种植记录, 计算阶段与建议。</p>
 */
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
            LocalDateTime plantedDateTime = r.getPlantingDate();
            if (plantedDateTime != null) {
                vo.setPlantingDate(plantedDateTime.toLocalDate());
            }
            // 生长周期: 后续可在 RecordVO 中加字段, 这里给个 90 天的兜底值
            int cycle = 90;
            vo.setGrowthCycleDays(cycle);
            int days = plantedDateTime == null
                    ? 0
                    : (int) ChronoUnit.DAYS.between(plantedDateTime.toLocalDate(), today);
            vo.setDaysPassed(Math.max(0, days));
            double pct = cycle == 0 ? 0 : (double) days / cycle;
            vo.setPhaseProgress(Math.max(0.0, Math.min(1.0, pct)));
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
        switch (phase) {
            case "苗期":
                return c + " 当前苗期, 建议保持土壤湿润, 及时除草间苗。";
            case "营养生长期":
                return c + " 进入营养生长, 追施氮肥一次, 注意防治蚜虫等虫害。";
            case "结果期":
                return c + " 进入结果期, 增施磷钾肥, 保持水分均衡, 关注病虫害。";
            case "采收期":
                return c + " 即将成熟, 关注天气, 及时安排采收与上市。";
            default:
                return c + " 已超出生长周期, 请尽快采收或清理。";
        }
    }
}
