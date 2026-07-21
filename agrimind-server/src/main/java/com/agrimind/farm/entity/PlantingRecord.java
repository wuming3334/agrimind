package com.agrimind.farm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 种植记录实体
 *
 * @author AgriMind
 */
@Data
@TableName("planting_record")
public class PlantingRecord implements Serializable {

    private Long id;
    private Long farmId;
    private Long cropId;
    private LocalDateTime plantingDate;
    private BigDecimal plantingArea;
    private BigDecimal expectedYield;
    private BigDecimal actualYield;
    private String images;
    private String notes;

    @TableLogic
    @JsonIgnore
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
