-- 分类及反馈管理增量迁移；人工确认目标库并备份后执行一次。
-- 本次仅管理端使用分类配置，用户端仍沿用固定枚举。
ALTER TABLE post_category
    ADD COLUMN is_enabled TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '管理端启停状态：0 停用，1 启用' AFTER is_publishable;

ALTER TABLE feedback
    ADD COLUMN status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'pending' COMMENT '处理状态：pending 待处理，processed 已处理' AFTER content,
    ADD COLUMN processed_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '处理管理员主键' AFTER status,
    ADD COLUMN processing_remark VARCHAR(200) NULL COMMENT '处理备注' AFTER processed_by;
