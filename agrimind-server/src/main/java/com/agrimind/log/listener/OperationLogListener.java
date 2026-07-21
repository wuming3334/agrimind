package com.agrimind.log.listener;

import com.agrimind.log.entity.OperationLog;
import com.agrimind.log.event.OperationLogEvent;
import com.agrimind.log.mapper.OperationLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 操作日志异步监听器
 * <p>
 * 收到事件后写入 operation_log 表;失败仅 warn,不抛回
 *
 * @author AgriMind
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationLogListener {

    private final OperationLogMapper operationLogMapper;

    @Async
    @EventListener
    public void handle(OperationLogEvent e) {
        try {
            OperationLog log = new OperationLog();
            log.setUserId(e.getUserId());
            log.setUsername(e.getUsername());
            log.setRole(e.getRole());
            log.setModule(e.getModule());
            log.setAction(e.getAction());
            log.setMethod(e.getMethod());
            log.setUrl(e.getUrl());
            log.setStatus(e.getStatus());
            log.setErrorMsg(e.getErrorMsg());
            log.setIp(e.getIp());
            log.setDuration(e.getDuration());
            log.setCreateTime(LocalDateTime.now());
            operationLogMapper.insert(log);
        } catch (Exception ex) {
            log.warn("[OperationLog] 写入日志失败: {}", ex.getMessage());
        }
    }
}
