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
 * 农场实体
 *
 * @author AgriMind
 */
@Data
@TableName("farm")
public class Farm implements Serializable {

    private Long id;
    private Long userId;
    private String name;
    private String address;
    private BigDecimal area;
    /** 经度(高德坐标系 GCJ02) */
    private BigDecimal longitude;
    /** 纬度(高德坐标系 GCJ02) */
    private BigDecimal latitude;
    /** 农场封面图URL */
    private String imageUrl;
    private String description;

    @TableLogic
    @JsonIgnore
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
