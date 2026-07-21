package com.agrimind.common.result;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 系统响应码
 *
 * @author AgriMind
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未认证或Token已过期"),
    FORBIDDEN(403, "无访问权限"),
    NOT_FOUND(404, "资源不存在"),
    CONFLICT(409, "资源冲突"),
    INTERNAL_ERROR(500, "服务器内部错误"),

    // 业务码
    USER_EXISTS(1001, "用户名已被使用"),
    USER_NOT_EXISTS(1002, "用户不存在"),
    PASSWORD_ERROR(1003, "密码错误"),
    FARM_HAS_CROPS(1004, "该农场下还有作物,请先删除作物"),
    FARM_HAS_RECORDS(1005, "该农场下还有种植记录,请先删除种植记录"),
    CROP_HAS_RECORDS(1006, "该作物还有种植记录引用,请先删除种植记录"),
    FILE_TOO_LARGE(1007, "文件大小超出限制"),
    FILE_TYPE_NOT_ALLOWED(1008, "不支持的文件类型"),
    AI_SERVICE_ERROR(1009, "AI服务异常,请稍后重试");

    private final Integer code;
    private final String message;
}
