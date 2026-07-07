package com.agrimind.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户查询条件(管理后台)
 *
 * @author AgriMind
 */
@Data
public class UserQuery {

    private Long pageNum = 1L;
    private Long pageSize = 20L;

    /** 关键字(模糊匹配 username / nickname;纯数字时按 id 精确匹配) */
    private String keyword;

    /** 角色(精确): user / admin / super_admin */
    private String role;

    /** 创建时间下限 */
    private LocalDateTime startTime;

    /** 创建时间上限 */
    private LocalDateTime endTime;
}
