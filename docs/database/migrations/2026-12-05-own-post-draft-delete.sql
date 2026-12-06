-- 为旧版未创建正式帖子的审核稿件提供软删除；不删除审核快照。
-- 仅用于尚无 is_deleted 列的存量库；已使用新版建表 SQL 的库跳过本文件。
ALTER TABLE content_audit
  ADD COLUMN is_deleted tinyint(1) NOT NULL DEFAULT 0 COMMENT '旧版未落库帖子稿件是否已删除';
