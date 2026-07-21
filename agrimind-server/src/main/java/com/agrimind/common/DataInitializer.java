package com.agrimind.common;

import cn.hutool.crypto.digest.BCrypt;
import com.agrimind.auth.entity.User;
import com.agrimind.auth.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 数据初始化器
 * <p>
 * 应用启动时确保超级管理员账号存在
 * 默认账号: admin / admin123 (role = super_admin)
 *
 * @author AgriMind
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(1)
public class DataInitializer implements CommandLineRunner {

    private static final String SUPER_ADMIN_USERNAME = "admin";
    private static final String SUPER_ADMIN_PASSWORD = "admin123";
    private static final String SUPER_ADMIN_ROLE = "super_admin";

    private final UserMapper userMapper;

    @Override
    public void run(String... args) {
        User admin = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, SUPER_ADMIN_USERNAME));

        if (admin == null) {
            admin = new User();
            admin.setUsername(SUPER_ADMIN_USERNAME);
            admin.setPassword(BCrypt.hashpw(SUPER_ADMIN_PASSWORD));
            admin.setNickname("超级管理员");
            admin.setRole(SUPER_ADMIN_ROLE);
            admin.setPhone("13800138000");
            userMapper.insert(admin);
            log.info("==============================================");
            log.info("[初始化] 超级管理员账号已创建");
            log.info("[初始化] 用户名: {}  密码: {}  角色: {}", SUPER_ADMIN_USERNAME, SUPER_ADMIN_PASSWORD, SUPER_ADMIN_ROLE);
            log.info("==============================================");
        } else if (!SUPER_ADMIN_ROLE.equals(admin.getRole())) {
            // 已存在 admin 账号但角色不是 super_admin, 自动提升
            admin.setRole(SUPER_ADMIN_ROLE);
            userMapper.updateById(admin);
            log.info("[初始化] 已将 admin 账号角色提升为 super_admin");
        } else {
            log.info("[初始化] 超级管理员账号已存在, 跳过创建");
        }
    }
}
