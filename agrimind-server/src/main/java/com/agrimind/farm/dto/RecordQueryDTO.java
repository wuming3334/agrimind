package com.agrimind.farm.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 种植记录查询参数
 *
 * @author AgriMind
 */
@Data
public class RecordQueryDTO {

    private Long farmId;
    private Long cropId;
    /** 模糊关键词(匹配作物名/农场名/备注) */
    private String keyword;
    /** 种植起始日(>=) */
    private LocalDate startDate;
    /** 种植截止日(<=) */
    private LocalDate endDate;
    /** 采收状态: all | pending | growing | harvested,默认 all 不过滤 */
    private String status = "all";
    private Integer page = 1;
    private Integer size = 10;
}
