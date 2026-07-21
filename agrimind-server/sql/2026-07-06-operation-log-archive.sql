-- ========================================
-- 操作日志归档表(2026-07-06)
-- ========================================

CREATE TABLE IF NOT EXISTS operation_log_archive (
    id               BIGINT       NOT NULL COMMENT '主表原始ID(也是归档表主键)',
    user_id          BIGINT       DEFAULT NULL COMMENT '操作人ID',
    username         VARCHAR(50)  DEFAULT NULL COMMENT '操作人用户名',
    role             VARCHAR(20)  DEFAULT NULL COMMENT '操作人角色',
    module           VARCHAR(50)  NOT NULL COMMENT '模块',
    action           VARCHAR(100) NOT NULL COMMENT '操作描述',
    method           VARCHAR(10)  NOT NULL COMMENT 'HTTP 方法',
    url              VARCHAR(255) NOT NULL COMMENT '请求URL',
    status           TINYINT      NOT NULL COMMENT '0 失败 1 成功',
    error_msg        VARCHAR(2000) DEFAULT NULL COMMENT '失败原因',
    ip               VARCHAR(50)  DEFAULT NULL COMMENT '客户端IP',
    duration         INT          NOT NULL COMMENT '耗时(毫秒)',
    create_time      DATETIME     NOT NULL COMMENT '原始发生时间',
    archived_at      DATETIME     NOT NULL COMMENT '归档时间',
    archived_by      BIGINT       DEFAULT NULL COMMENT '归档操作人ID',
    archived_by_name VARCHAR(50)  DEFAULT NULL COMMENT '归档操作人用户名',
    PRIMARY KEY (id),
    KEY idx_archived_at (archived_at),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志归档表';
