package com.agrimind.admin.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 种植记录查询条件(管理后台)
 *
 * @author AgriMind
 */
@Data
public class RecordQuery {

    private Long pageNum = 1L;
    private Long pageSize = 20L;

    /** 关键字(模糊匹配 notes 备注) */
    private String keyword;

    /** 所属农场 ID(精确) */
    private Long farmId;

    /** 所属作物 ID(精确) */
    private Long cropId;

    /** 种植面积下限(亩) */
    private BigDecimal minPlantingArea;

    /** 种植面积上限(亩) */
    private BigDecimal maxPlantingArea;

    /** 种植日期下限 */
    private LocalDateTime startDate;

    /** 种植日期上限 */
    private LocalDateTime endDate;

    /** 采收状态: true=已采收(actualYield IS NOT NULL),false=未采收(null) */
    private Boolean harvested;
}
