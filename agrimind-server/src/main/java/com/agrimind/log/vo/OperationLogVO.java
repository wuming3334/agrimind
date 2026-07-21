package com.agrimind.log.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志 VO(前端展示)
 *
 * @author AgriMind
 */
@Data
public class OperationLogVO {
    private Long id;
    private Long userId;
    private String username;
    private String role;
    private String module;
    private String action;
    private String method;
    private String url;
    private Integer status;
    private String errorMsg;
    private String ip;
    private Integer duration;
    private LocalDateTime createTime;
}
