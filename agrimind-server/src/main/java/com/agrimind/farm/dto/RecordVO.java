package com.agrimind.farm.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 种植记录视图对象(含作物名等关联字段)
 *
 * @author AgriMind
 */
@Data
public class RecordVO {

    private Long id;
    private Long farmId;
    private String farmName;
    private Long cropId;
    private String cropName;
    private LocalDateTime plantingDate;
    private BigDecimal plantingArea;
    private BigDecimal expectedYield;
    private BigDecimal actualYield;
    private String images;
    private String notes;
    private LocalDateTime createTime;
}
