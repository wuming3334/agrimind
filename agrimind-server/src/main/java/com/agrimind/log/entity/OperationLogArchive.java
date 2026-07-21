package com.agrimind.log.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志归档实体
 *
 * @author AgriMind
 */
@Data
@TableName("operation_log_archive")
public class OperationLogArchive implements Serializable {

    @TableId(type = IdType.INPUT)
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
    private LocalDateTime archivedAt;
    private Long archivedBy;
    private String archivedByName;
}
