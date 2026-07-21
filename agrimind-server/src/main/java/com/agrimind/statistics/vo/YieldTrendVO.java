package com.agrimind.statistics.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产量趋势视图对象(按种植时间月份聚合)
 *
 * @author AgriMind
 */
@Data
public class YieldTrendVO {
    /** 月份, 格式: yyyy-MM */
    private String month;
    /** 当月实际产量合计 */
    private BigDecimal totalYield;
}
