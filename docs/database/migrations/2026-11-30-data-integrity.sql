-- MySQL 8.0.16+；执行前备份并停止写入。此文件不会由应用自动执行。
-- 先检查历史孤儿数据；以下计数必须为 0，否则先人工订正，不要直接移除查询兜底。
SELECT COUNT(*) AS orphan_posts FROM post AS p
LEFT JOIN campus_user AS u ON u.id = p.author_id
LEFT JOIN post_category AS c ON c.id = p.category_id
WHERE ISNULL(u.id) OR ISNULL(c.id);
SELECT COUNT(*) AS orphan_comments FROM post_comment AS c
LEFT JOIN post AS p ON p.id = c.post_id LEFT JOIN campus_user AS u ON u.id = c.author_id
WHERE ISNULL(p.id) OR ISNULL(u.id);

-- 其他关联也必须不存在孤儿记录；这里只检查记录存在性，逻辑删除记录仍保留历史关联。
SELECT 'media_owner' AS relation_name, COUNT(*) AS orphan_count FROM media_object AS m
LEFT JOIN campus_user AS u ON u.id = m.owner_id WHERE ISNULL(u.id)
UNION ALL
SELECT 'user_avatar', COUNT(*) FROM campus_user AS u LEFT JOIN media_object AS m ON m.id = u.avatar_media_id
WHERE NOT ISNULL(u.avatar_media_id) AND ISNULL(m.id)
UNION ALL
SELECT 'session_user', COUNT(*) FROM user_session AS s LEFT JOIN campus_user AS u ON u.id = s.user_id WHERE ISNULL(u.id)
UNION ALL
SELECT 'post_media', COUNT(*) FROM post_media AS pm LEFT JOIN post AS p ON p.id = pm.post_id
LEFT JOIN media_object AS m ON m.id = pm.media_id WHERE ISNULL(p.id) OR ISNULL(m.id)
UNION ALL
SELECT 'comment_references', COUNT(*) FROM post_comment AS c
LEFT JOIN post_comment AS root ON root.id = c.root_comment_id AND root.post_id = c.post_id
LEFT JOIN post_comment AS target ON target.id = c.reply_to_comment_id AND target.post_id = c.post_id
LEFT JOIN media_object AS m ON m.id = c.media_id
WHERE (NOT ISNULL(c.root_comment_id) AND ISNULL(root.id))
   OR (NOT ISNULL(c.reply_to_comment_id) AND ISNULL(target.id)) OR (NOT ISNULL(c.media_id) AND ISNULL(m.id))
UNION ALL
SELECT 'post_like', COUNT(*) FROM post_like AS l LEFT JOIN post AS p ON p.id = l.post_id
LEFT JOIN campus_user AS u ON u.id = l.user_id WHERE ISNULL(p.id) OR ISNULL(u.id)
UNION ALL
SELECT 'comment_like', COUNT(*) FROM comment_like AS l LEFT JOIN post_comment AS c ON c.id = l.comment_id
LEFT JOIN campus_user AS u ON u.id = l.user_id WHERE ISNULL(c.id) OR ISNULL(u.id)
UNION ALL
SELECT 'favorite', COUNT(*) FROM post_favorite AS f LEFT JOIN post AS p ON p.id = f.post_id
LEFT JOIN campus_user AS u ON u.id = f.user_id WHERE ISNULL(p.id) OR ISNULL(u.id)
UNION ALL
SELECT 'notification', COUNT(*) FROM notification AS n LEFT JOIN campus_user AS actor ON actor.id = n.actor_id
LEFT JOIN campus_user AS recipient ON recipient.id = n.recipient_id LEFT JOIN post AS p ON p.id = n.post_id
LEFT JOIN post_comment AS c ON c.id = n.comment_id AND c.post_id = n.post_id
WHERE ISNULL(actor.id) OR ISNULL(recipient.id) OR ISNULL(p.id) OR (NOT ISNULL(n.comment_id) AND ISNULL(c.id))
UNION ALL
SELECT 'report', COUNT(*) FROM post_report AS r LEFT JOIN post AS p ON p.id = r.post_id
LEFT JOIN campus_user AS u ON u.id = r.reporter_id WHERE ISNULL(p.id) OR ISNULL(u.id)
UNION ALL
SELECT 'report_media', COUNT(*) FROM report_media AS rm LEFT JOIN post_report AS r ON r.id = rm.report_id
LEFT JOIN media_object AS m ON m.id = rm.media_id WHERE ISNULL(r.id) OR ISNULL(m.id)
UNION ALL
SELECT 'feedback', COUNT(*) FROM feedback AS f LEFT JOIN campus_user AS u ON u.id = f.user_id WHERE ISNULL(u.id);

ALTER TABLE campus_user ADD COLUMN is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是';
ALTER TABLE post_category ADD COLUMN is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是';
ALTER TABLE post_comment ADD COLUMN is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是';
ALTER TABLE post_report ADD COLUMN is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是';
ALTER TABLE feedback ADD COLUMN is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是';
-- 帖子关键词搜索已走 Elasticsearch；先移除遗留全文索引，避免加列退化为整表复制。
ALTER TABLE post DROP INDEX ft_post_content, ALGORITHM=INPLACE, LOCK=NONE;
-- 删除全文索引后仍可能保留内部 FTS 列，使用显式在线重建，禁止退回 COPY。
ALTER TABLE post ADD COLUMN is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是', ALGORITHM=INPLACE, LOCK=NONE;
UPDATE post SET is_deleted = 1, update_time = update_time WHERE NOT ISNULL(remove_time);
ALTER TABLE post
    DROP INDEX idx_post_feed, DROP INDEX idx_post_hot,
    DROP INDEX idx_post_category_feed, DROP INDEX idx_post_author_feed,
    DROP COLUMN remove_time,
    ADD INDEX idx_post_feed (is_deleted, is_pinned DESC, pin_order DESC, create_time DESC, id DESC),
    ADD INDEX idx_post_hot (is_deleted, view_count DESC, create_time DESC, id DESC),
    ADD INDEX idx_post_category_feed (category_id, is_deleted, is_pinned DESC, pin_order DESC, create_time DESC, id DESC),
    ADD INDEX idx_post_author_feed (author_id, is_deleted, is_pinned DESC, pin_order DESC, create_time DESC, id DESC);

-- 历史已删除帖子同步清理有效关联，附件、举报证据和文件保留。
START TRANSACTION;
UPDATE post_comment AS c JOIN post AS p ON p.id = c.post_id
SET c.is_deleted = 1, c.update_time = c.update_time WHERE p.is_deleted = 1 AND c.is_deleted = 0;
UPDATE post_report AS r JOIN post AS p ON p.id = r.post_id
SET r.is_deleted = 1, r.update_time = r.update_time WHERE p.is_deleted = 1 AND r.is_deleted = 0;
DELETE l FROM post_like AS l JOIN post AS p ON p.id = l.post_id WHERE p.is_deleted = 1;
DELETE f FROM post_favorite AS f JOIN post AS p ON p.id = f.post_id WHERE p.is_deleted = 1;
DELETE l FROM comment_like AS l JOIN post_comment AS c ON c.id = l.comment_id WHERE c.is_deleted = 1;
DELETE n FROM notification AS n JOIN post AS p ON p.id = n.post_id
LEFT JOIN post_comment AS c ON c.id = n.comment_id WHERE p.is_deleted = 1 OR c.is_deleted = 1;
COMMIT;
-- task 表及既有任务处理逻辑不变。

ALTER TABLE post_comment
    DROP INDEX idx_comment_thread, DROP INDEX idx_comment_author_id,
    ADD INDEX idx_comment_thread (post_id, root_comment_id, is_deleted, create_time, id),
    ADD INDEX idx_comment_author_id (author_id, is_deleted, post_id, id);
