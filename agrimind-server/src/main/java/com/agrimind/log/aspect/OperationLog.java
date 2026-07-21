package com.agrimind.log.aspect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解,打在 Controller 方法上
 * <p>
 * AOP 切面会拦截该方法,异步写入操作日志表
 *
 * @author AgriMind
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {
    /** 操作描述,如 "新增农场" */
    String value();
    /** 模块名,缺省时从 Controller 类名推断(如 FarmController → farm) */
    String module() default "";
}
