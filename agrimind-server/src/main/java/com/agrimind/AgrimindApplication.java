package com.agrimind;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * AgriMind AI 智慧农业管理系统 - 主启动类
 *
 * @author AgriMind
 */
@SpringBootApplication
@EnableAsync
@MapperScan(basePackages = "com.agrimind.**.mapper")
public class AgrimindApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgrimindApplication.class, args);
        System.out.println("\n" +
                "==================================================\n" +
                "  AgriMind AI 智慧农业管理系统 启动成功\n" +
                "  访问地址: http://localhost:8080\n" +
                "  API 文档: http://localhost:8080/swagger-ui.html\n" +
                "==================================================\n");
    }
}
