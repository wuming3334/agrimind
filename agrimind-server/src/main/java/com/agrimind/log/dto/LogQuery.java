package com.agrimind.log.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志查询条件
 *
 * @author AgriMind
 */
@Data
public class LogQuery {
    private Long pageNum = 1L;
    private Long pageSize = 20L;
    /** 模块(模糊匹配) */
    private String module;
    /** 用户名(模糊匹配) */
    private String username;
    /** 0 失败 1 成功 */
    private Integer status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
}
