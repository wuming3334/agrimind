package com.agrimind.admin.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 农场查询条件(管理后台)
 *
 * @author AgriMind
 */
@Data
public class FarmQuery {

    private Long pageNum = 1L;
    private Long pageSize = 20L;

    /** 关键字(模糊匹配 name / address) */
    private String keyword;

    /** 所属用户 ID(精确) */
    private Long userId;

    /** 面积下限(亩) */
    private BigDecimal minArea;

    /** 面积上限(亩) */
    private BigDecimal maxArea;

    /** 创建时间下限 */
    private LocalDateTime startTime;

    /** 创建时间上限 */
    private LocalDateTime endTime;
}
