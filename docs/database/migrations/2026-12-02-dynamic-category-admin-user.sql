-- 先备份；适用于已执行 2026-12-01-admin-category-feedback.sql 的数据库。
-- 删除启停字段会丢弃旧启停状态；不修改 is_deleted 或 is_publishable。
-- 管理员表只改名，保留现有记录、密码摘要与索引。应用与数据库须配套切换。
ALTER TABLE post_category DROP COLUMN is_enabled;
RENAME TABLE admin_account TO admin_user;
