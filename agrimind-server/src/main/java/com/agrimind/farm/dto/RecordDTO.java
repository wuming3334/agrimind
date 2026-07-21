package com.agrimind.farm.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 种植记录保存请求
 *
 * @author AgriMind
 */
@Data
public class RecordDTO {

    @NotNull(message = "作物ID不能为空")
    private Long cropId;

    @NotNull(message = "种植时间不能为空")
    private LocalDateTime plantingDate;

    private BigDecimal plantingArea;
    private BigDecimal expectedYield;
    private BigDecimal actualYield;

    @Size(max = 1000, message = "图片URL过长")
    private String images;

    @Size(max = 500, message = "备注最多 500 字符")
    private String notes;
}
