package com.agrimind.log.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.LocalDateTime;

/**
 * 操作日志事件
 * <p>
 * 切面在 finally 块中发布,异步监听器消费后入库
 *
 * @author AgriMind
 */
@Getter
public class OperationLogEvent extends ApplicationEvent {

    private final Long userId;
    private final String username;
    private final String role;
    private final String module;
    private final String action;
    private final String method;
    private final String url;
    private final Integer status;
    private final String errorMsg;
    private final String ip;
    private final Integer duration;

    public OperationLogEvent(Object source,
                             Long userId, String username, String role,
                             String module, String action,
                             String method, String url,
                             Integer status, String errorMsg,
                             String ip, Integer duration) {
        super(source);
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.module = module;
        this.action = action;
        this.method = method;
        this.url = url;
        this.status = status;
        this.errorMsg = errorMsg;
        this.ip = ip;
        this.duration = duration;
    }

    public LocalDateTime getCreateTime() {
        return LocalDateTime.now();
    }
}
