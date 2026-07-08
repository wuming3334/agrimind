package com.agrimind.farm.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 农事提醒 VO
 * <p>Dashboard 顶部展示, 含阶段/建议/进度等</p>
 */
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
    /** 已种植天数 */
    private Integer daysPassed;
    private BigDecimal plantingArea;
    /** 阶段: 苗期/营养生长期/结果期/采收期/已超期 */
    private String phase;
    /** 0~1 的进度比例 */
    private Double phaseProgress;
    /** 农事建议 */
    private String advice;
}
