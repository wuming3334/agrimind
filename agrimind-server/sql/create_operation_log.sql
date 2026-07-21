USE agrimind;

CREATE TABLE IF NOT EXISTS `operation_log` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `user_id`     BIGINT      DEFAULT NULL COMMENT '操作人ID(未登录为空)',
    `username`    VARCHAR(50) DEFAULT NULL COMMENT '操作人用户名',
    `role`        VARCHAR(20) DEFAULT NULL COMMENT '操作人角色',
    `module`      VARCHAR(50) NOT NULL COMMENT '模块',
    `action`      VARCHAR(100) NOT NULL COMMENT '操作描述',
    `method`      VARCHAR(10) NOT NULL COMMENT 'HTTP方法',
    `url`         VARCHAR(255) NOT NULL COMMENT '请求URL',
    `status`      TINYINT     NOT NULL COMMENT '0失败1成功',
    `error_msg`   VARCHAR(2000) DEFAULT NULL COMMENT '失败原因',
    `ip`          VARCHAR(50) DEFAULT NULL COMMENT '客户端IP',
    `duration`    INT         NOT NULL COMMENT '耗时毫秒',
    `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

DESC operation_log;
SHOW INDEX FROM operation_log;
