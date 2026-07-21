package com.agrimind.log.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志实体
 *
 * @author AgriMind
 */
@Data
@TableName("operation_log")
public class OperationLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作人ID(未登录为空) */
    private Long userId;
    /** 操作人用户名 */
    private String username;
    /** 操作人角色 */
    private String role;
    /** 模块(auth/farm/crop/record/ai/upload) */
    private String module;
    /** 操作描述 */
    private String action;
    /** HTTP 方法 */
    private String method;
    /** 请求URL */
    private String url;
    /** 0 失败 1 成功 */
    private Integer status;
    /** 失败原因 */
    private String errorMsg;
    /** 客户端IP */
    private String ip;
    /** 耗时(毫秒) */
    private Integer duration;
    /** 发生时间 */
    private LocalDateTime createTime;
}
