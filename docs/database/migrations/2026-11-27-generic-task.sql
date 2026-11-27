-- 已有 post_search_sync_task 表升级使用；保留任务主键、状态、错误与时间。
RENAME TABLE post_search_sync_task TO task;
ALTER TABLE task
    CHANGE COLUMN post_id business_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '任务所属业务标识，由任务类型解释',
    ADD COLUMN task_type VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'post_search_sync' COMMENT '任务类型，如 post_search_sync' AFTER id,
    DROP INDEX idx_post_search_sync_pending,
    ADD INDEX idx_task_type_status_id (task_type, status, id),
    DROP CHECK chk_post_search_sync_status,
    ADD CONSTRAINT chk_task_status CHECK (status IN (0, 1, 2)),
    COMMENT = '通用业务任务，每次相关操作独立登记，不自动重试';
ALTER TABLE task ALTER COLUMN task_type DROP DEFAULT;
