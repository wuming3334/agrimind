package com.agrimind.statistics.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 种植面积统计视图对象
 *
 * @author AgriMind
 */
@Data
public class AreaStatVO {
    private String cropName;
    private BigDecimal totalArea;
}
