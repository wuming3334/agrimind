package com.agrimind.log.aspect;

import com.agrimind.common.security.UserContext;
import com.agrimind.log.event.OperationLogEvent;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 操作日志切面
 * <p>
 * 拦截所有标了 {@link OperationLog} 的方法,执行后发布 OperationLogEvent
 *
 * @author AgriMind
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final ApplicationEventPublisher publisher;

    @Around("@annotation(annotation)")
    public Object around(ProceedingJoinPoint pjp, OperationLog annotation) throws Throwable {
        long start = System.nanoTime();
        Integer status = 1;
        String errorMsg = null;
        try {
            return pjp.proceed();
        } catch (Throwable e) {
            status = 0;
            errorMsg = e.getMessage();
            if (errorMsg != null && errorMsg.length() > 2000) {
                errorMsg = errorMsg.substring(0, 2000);
            }
            throw e;
        } finally {
            try {
                long cost = (System.nanoTime() - start) / 1_000_000;
                HttpServletRequest req = ((ServletRequestAttributes)
                        RequestContextHolder.getRequestAttributes()).getRequest();
                String module = annotation.module().isEmpty()
                        ? inferModule(pjp) : annotation.module();
                OperationLogEvent event = new OperationLogEvent(this,
                        UserContext.getUserId(),
                        UserContext.getUsername(),
                        UserContext.getRole(),
                        module, annotation.value(),
                        req.getMethod(), req.getRequestURI(),
                        status, errorMsg,
                        req.getRemoteAddr(), (int) cost);
                publisher.publishEvent(event);
            } catch (Exception ex) {
                // 日志记录失败不阻断业务
                log.warn("[OperationLog] 发布事件失败: {}", ex.getMessage());
            }
        }
    }

    /** 从 Controller 类名推断模块名:FarmController → farm */
    private String inferModule(ProceedingJoinPoint pjp) {
        String name = pjp.getTarget().getClass().getSimpleName();
        return name.replaceAll("Controller$", "").toLowerCase();
    }
}
