package com.agrimind.statistics.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 产量统计视图对象
 *
 * @author AgriMind
 */
@Data
public class YieldStatVO {
    private String cropName;
    private BigDecimal totalYield;
}
