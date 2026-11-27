-- 仅增加帖子搜索同步任务表，不回填历史帖子，不修改现有帖子数据。
CREATE TABLE IF NOT EXISTS post_search_sync_task (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '同步任务主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '需要同步的帖子主键',
    status TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '任务状态：0 待处理，1 成功，2 失败',
    error_reason VARCHAR(128) NOT NULL DEFAULT '' COMMENT '精简错误摘要，不存储原始响应及敏感信息',
    complete_time DATETIME(6) NULL COMMENT '同步成功时间',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    KEY idx_post_search_sync_pending (status, id),
    CONSTRAINT chk_post_search_sync_status CHECK (status IN (0, 1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子搜索同步任务，每次相关操作独立登记，不自动重试';
