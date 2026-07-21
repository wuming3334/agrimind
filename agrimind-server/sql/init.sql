-- ============================================================
-- AgriMind 数据库初始化脚本
-- 数据库: MySQL 8.0+
-- 字符集: utf8mb4
-- 数据库名: agrimind
-- 日期: 2026-07-04
-- ============================================================

DROP DATABASE IF EXISTS `agrimind`;
CREATE DATABASE `agrimind` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `agrimind`;

-- ---------- 1. 用户表 ----------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    `username`    VARCHAR(50)  NOT NULL COMMENT '用户名',
    `password`    VARCHAR(255) NOT NULL COMMENT '密码(BCrypt加密)',
    `nickname`    VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
    `phone`       VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    `avatar`      VARCHAR(500) DEFAULT NULL COMMENT '头像URL',
    `role`        VARCHAR(20)  NOT NULL DEFAULT 'user' COMMENT '角色(user普通用户 super_admin超级管理员)',
    `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除(0未删 1已删)',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`, `deleted`),
    KEY `idx_role` (`role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ---------- 2. 农场表 ----------
DROP TABLE IF EXISTS `farm`;
CREATE TABLE `farm` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '农场ID',
    `user_id`     BIGINT        NOT NULL COMMENT '所属用户ID',
    `name`        VARCHAR(100)  NOT NULL COMMENT '农场名称',
    `address`     VARCHAR(255)  DEFAULT NULL COMMENT '农场地址',
    `area`        DECIMAL(10,2) DEFAULT NULL COMMENT '农场面积(亩)',
    `longitude`   DECIMAL(10,6) DEFAULT NULL COMMENT '经度(高德 GCJ02)',
    `latitude`    DECIMAL(10,6) DEFAULT NULL COMMENT '纬度(高德 GCJ02)',
    `image_url`   VARCHAR(255)  DEFAULT NULL COMMENT '农场封面图URL',
    `description` VARCHAR(500)  DEFAULT NULL COMMENT '描述',
    `deleted`     TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除(0未删 1已删)',
    `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='农场表';

-- ---------- 3. 农作物档案表 ----------
DROP TABLE IF EXISTS `crop`;
CREATE TABLE `crop` (
    `id`                BIGINT        NOT NULL AUTO_INCREMENT COMMENT '作物ID',
    `farm_id`           BIGINT        NOT NULL COMMENT '所属农场ID',
    `name`              VARCHAR(100)  NOT NULL COMMENT '作物名称',
    `category`          VARCHAR(50)   DEFAULT NULL COMMENT '种类(蔬菜/粮食/水果等)',
    `growth_cycle_days` INT           DEFAULT NULL COMMENT '生长周期(天)',
    `description`       VARCHAR(500)  DEFAULT NULL COMMENT '描述',
    `image`             VARCHAR(500)  DEFAULT NULL COMMENT '图片URL',
    `deleted`           TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除(0未删 1已删)',
    `create_time`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_farm_id` (`farm_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='农作物档案表';

-- ---------- 4. 种植记录表 ----------
DROP TABLE IF EXISTS `planting_record`;
CREATE TABLE `planting_record` (
    `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '记录ID',
    `farm_id`        BIGINT        NOT NULL COMMENT '所属农场ID',
    `crop_id`        BIGINT        NOT NULL COMMENT '关联作物ID',
    `planting_date`  DATETIME      NOT NULL COMMENT '种植时间',
    `planting_area`  DECIMAL(10,2) DEFAULT NULL COMMENT '种植面积(亩)',
    `expected_yield` DECIMAL(10,2) DEFAULT NULL COMMENT '预计产量(公斤)',
    `actual_yield`   DECIMAL(10,2) DEFAULT NULL COMMENT '实际产量(公斤)',
    `images`         VARCHAR(1000) DEFAULT NULL COMMENT '图片URL(逗号分隔)',
    `notes`          VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `deleted`        TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除(0未删 1已删)',
    `create_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_farm_id` (`farm_id`),
    KEY `idx_crop_id` (`crop_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='种植记录表';

-- ---------- 5. 聊天会话表 ----------
DROP TABLE IF EXISTS `chat_session`;
CREATE TABLE `chat_session` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '会话ID',
    `user_id`     BIGINT       NOT NULL COMMENT '所属用户ID',
    `title`       VARCHAR(100) NOT NULL COMMENT '会话标题(默认取首条消息截断)',
    `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除(0未删 1已删)',
    `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天会话表';

-- ---------- 6. 聊天消息表 ----------
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message` (
    `id`          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '消息ID',
    `session_id`  BIGINT   NOT NULL COMMENT '所属会话ID',
    `role`        VARCHAR(20) NOT NULL COMMENT '角色(user/assistant)',
    `content`     TEXT     NOT NULL COMMENT '消息内容',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表';

-- ---------- 7. 操作日志表 ----------
DROP TABLE IF EXISTS `operation_log`;
CREATE TABLE `operation_log` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `user_id`     BIGINT      DEFAULT NULL COMMENT '操作人ID(未登录为空)',
    `username`    VARCHAR(50) DEFAULT NULL COMMENT '操作人用户名',
    `role`        VARCHAR(20) DEFAULT NULL COMMENT '操作人角色',
    `module`      VARCHAR(50) NOT NULL COMMENT '模块(auth/farm/crop/record/ai/upload)',
    `action`      VARCHAR(100) NOT NULL COMMENT '操作描述(取自注解)',
    `method`      VARCHAR(10) NOT NULL COMMENT 'HTTP 方法(POST/PUT/DELETE)',
    `url`         VARCHAR(255) NOT NULL COMMENT '请求URL',
    `status`      TINYINT     NOT NULL COMMENT '0 失败 1 成功',
    `error_msg`   VARCHAR(2000) DEFAULT NULL COMMENT '失败原因(>2000 截断)',
    `ip`          VARCHAR(50) DEFAULT NULL COMMENT '客户端IP',
    `duration`    INT         NOT NULL COMMENT '耗时(毫秒)',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- ---------- 超级管理员账号由 DataInitializer 在应用启动时自动创建 ----------
-- 默认账号: admin / admin123 (role = super_admin)
