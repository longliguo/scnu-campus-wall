-- 管理端 MVP 增量迁移；人工确认目标库并备份后执行一次。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET time_zone = '+00:00';

CREATE TABLE admin_account (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '管理员主键',
    username VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '管理员登录名',
    password_hash VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'BCrypt 密码摘要',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='独立后台管理员账号';

ALTER TABLE campus_user
    ADD COLUMN is_banned TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否封禁：0 否，1 是',
    ADD INDEX idx_user_moderation (is_deleted, create_time DESC, id DESC);

ALTER TABLE post_report
    ADD COLUMN status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'pending' COMMENT '处理状态：pending 待处理，accepted 成立，rejected 驳回',
    ADD COLUMN processed_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '处理管理员主键',
    ADD COLUMN processed_at DATETIME(6) NULL COMMENT '处理时间',
    ADD COLUMN processing_reason VARCHAR(200) NULL COMMENT '管理员处理原因',
    ADD INDEX idx_report_moderation (is_deleted, status, create_time DESC, id DESC);
