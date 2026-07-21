package com.agrimind.farm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 作物请求
 *
 * @author AgriMind
 */
@Data
public class CropRequest {

    @NotBlank(message = "作物名称不能为空")
    @Size(max = 100, message = "作物名称最多 100 字符")
    private String name;

    @Size(max = 50, message = "种类最多 50 字符")
    private String category;

    private Integer growthCycleDays;

    @Size(max = 500, message = "描述最多 500 字符")
    private String description;

    @Size(max = 500, message = "图片URL过长")
    private String image;
}
