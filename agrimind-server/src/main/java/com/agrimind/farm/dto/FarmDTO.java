package com.agrimind.farm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 农场保存请求
 *
 * @author AgriMind
 */
@Data
public class FarmDTO {

    @NotBlank(message = "农场名称不能为空")
    @Size(max = 100, message = "农场名称最多 100 字符")
    private String name;

    @Size(max = 255, message = "农场地址最多 255 字符")
    private String address;

    private BigDecimal area;

    /** 经度(高德 GCJ02),用于天气查询与地图定位 */
    private BigDecimal longitude;
    /** 纬度(高德 GCJ02) */
    private BigDecimal latitude;

    @Size(max = 255, message = "封面图URL最多 255 字符")
    private String imageUrl;

    @Size(max = 500, message = "描述最多 500 字符")
    private String description;
}
