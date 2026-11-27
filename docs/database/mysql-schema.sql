-- 南海华师校园墙：MySQL 8.0.16+ 初始化脚本，仅用于空 schema。
-- 连接统一使用 UTC；对外标识和内部主键分别映射。
-- 建表参考：阿里巴巴《Java 开发手册（黄山版）》MySQL 数据库章节。
-- 主键使用 MySQL 固定名称 PRIMARY；业务唯一索引使用 uk_，普通索引使用 idx_。
-- 关联完整性由应用校验。时间排序以 UUID 作同时间的稳定次序。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET time_zone = '+00:00';

CREATE TABLE campus_user (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '用户内部主键',
    user_code VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外用户标识，兼容现有字符串账号',
    nickname VARCHAR(24) NOT NULL COMMENT '用户显示昵称',
    avatar_media_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '头像文件主键，空表示使用默认头像',
    verification_status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'unverified' COMMENT '校园认证状态：unverified 未认证，verified 已认证',
    campus_role VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '已认证身份：student 在校生，freshman 新生，alumni 校友；未认证为空',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_code (user_code),
    KEY idx_user_avatar_media_id (avatar_media_id),
    CONSTRAINT chk_user_verification CHECK (
        (verification_status = 'verified' AND NOT ISNULL(campus_role) AND campus_role IN ('student', 'freshman', 'alumni'))
        OR (verification_status = 'unverified' AND ISNULL(campus_role)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='校园墙用户资料与认证结果';

CREATE TABLE user_session (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '登录会话主键',
    token_hash BINARY(32) NOT NULL COMMENT '会话令牌的 SHA-256 摘要，不保存原文',
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '会话所属用户主键',
    expires_at DATETIME(6) NOT NULL COMMENT '会话失效时间',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_token_hash (token_hash),
    KEY idx_session_expires_at (expires_at),
    KEY idx_session_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户登录会话';

CREATE TABLE media_object (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '媒体文件内部主键',
    media_code CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外媒体 UUID，用于兼容现有上传标识',
    owner_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '上传用户主键',
    bucket_name VARCHAR(63) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'MinIO 存储桶名称',
    object_key VARBINARY(1024) NOT NULL COMMENT 'MinIO 对象键 UTF-8 字节，区分大小写',
    content_type VARCHAR(127) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '校验后的 MIME 类型：image/jpeg、image/png 或 image/gif',
    byte_size INT UNSIGNED NOT NULL COMMENT '文件字节数，最大 5 MiB',
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'pending' COMMENT '上传状态：pending 待确认，ready 可用，failed 失败',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_media_code (media_code),
    UNIQUE KEY uk_media_bucket_object (bucket_name, object_key),
    KEY idx_media_cleanup (status, update_time, id),
    KEY idx_media_owner_id (owner_id),
    CONSTRAINT chk_media_size CHECK (byte_size BETWEEN 1 AND 5242880),
    CONSTRAINT chk_media_status CHECK (status IN ('pending', 'ready', 'failed')),
    CONSTRAINT chk_media_content_type CHECK (content_type IN ('image/jpeg', 'image/png', 'image/gif'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='MinIO 媒体对象元数据，不存二进制正文和签名链接';

CREATE TABLE post_category (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子分类内部主键',
    code VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外稳定分类代码',
    label VARCHAR(24) NOT NULL COMMENT '分类展示名称',
    sort_order SMALLINT UNSIGNED NOT NULL COMMENT '展示顺序，值越小越靠前',
    is_publishable TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '用户是否可发布：0 否，1 是',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (code),
    CONSTRAINT chk_category_publishable CHECK (is_publishable IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子分类和仅供展示的专题入口';

INSERT INTO post_category (code, label, sort_order, is_publishable) VALUES
    ('used', '二手闲置', 10, 1), ('help', '打听求助', 20, 1),
    ('life', '分享生活', 30, 1), ('talk', '吐槽爆料', 40, 1),
    ('social', '恋爱社交', 50, 1), ('group', '拼车拼单', 60, 1),
    ('feature', '校花校草', 70, 0);

CREATE TABLE post (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子内部主键',
    author_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '发帖用户主键',
    category_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '帖子分类主键',
    content VARCHAR(2000) NOT NULL COMMENT '帖子正文',
    contact_type VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '联系渠道：wechat 微信，qq QQ；未提供为空',
    contact_account VARCHAR(32) NULL COMMENT '联系账号；未提供为空',
    is_pinned TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否置顶：0 否，1 是',
    pin_order INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '置顶排序，值越大越靠前，普通帖为 0',
    remove_time DATETIME(6) NULL COMMENT '软删除时间，空表示可见',
    view_count BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '累计浏览次数，供热榜排序',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    KEY idx_post_feed (remove_time, is_pinned DESC, pin_order DESC, create_time DESC, id DESC),
    KEY idx_post_hot (remove_time, view_count DESC, create_time DESC, id DESC),
    FULLTEXT INDEX ft_post_content (content) WITH PARSER ngram,
    KEY idx_post_category_feed (category_id, remove_time, is_pinned DESC, pin_order DESC, create_time DESC, id DESC),
    KEY idx_post_author_feed (author_id, remove_time, is_pinned DESC, pin_order DESC, create_time DESC, id DESC),
    CONSTRAINT chk_post_contact CHECK (
        (ISNULL(contact_type) AND ISNULL(contact_account))
        OR (NOT ISNULL(contact_type) AND contact_type IN ('wechat', 'qq')
            AND NOT ISNULL(contact_account) AND CHAR_LENGTH(TRIM(contact_account)) > 0)),
    CONSTRAINT chk_post_pinned CHECK (is_pinned IN (0, 1)),
    CONSTRAINT chk_post_pin_order CHECK (is_pinned = 1 OR pin_order = 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='校园帖子，含置顶、软删除、浏览量及可选联系方式';

CREATE TABLE IF NOT EXISTS task (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '任务主键',
    task_type VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '任务类型，如 post_search_sync',
    business_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '任务所属业务标识，由任务类型解释',
    status TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '任务状态：0 待处理，1 成功，2 失败',
    error_reason VARCHAR(128) NOT NULL DEFAULT '' COMMENT '精简错误摘要，不存储原始响应及敏感信息',
    complete_time DATETIME(6) NULL COMMENT '任务成功时间',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    KEY idx_task_type_status_id (task_type, status, id),
    CONSTRAINT chk_task_status CHECK (status IN (0, 1, 2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通用业务任务，每次相关操作独立登记，不自动重试';

CREATE TABLE post_media (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子图片关联主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '所属帖子主键',
    media_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '图片文件主键',
    position_no TINYINT UNSIGNED NOT NULL COMMENT '图片展示序号，取值 1 至 9',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_media_position (post_id, position_no),
    KEY idx_post_media_media_id (media_id),
    CONSTRAINT chk_post_media_position CHECK (position_no BETWEEN 1 AND 9)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子与有序图片的关联';

CREATE TABLE post_comment (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '评论主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '所属帖子主键',
    author_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '评论作者主键',
    root_comment_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '顶层评论主键，顶层评论自身为空',
    reply_to_comment_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '实际回复目标主键，顶层评论为空',
    content VARCHAR(500) NOT NULL DEFAULT '' COMMENT '评论正文，纯图片评论可为空字符串',
    media_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '可选单张评论图片主键',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_comment_post_id (post_id, id),
    KEY idx_comment_thread (post_id, root_comment_id, create_time, id),
    KEY idx_comment_reply_target (post_id, reply_to_comment_id),
    KEY idx_comment_author_id (author_id),
    KEY idx_comment_media_id (media_id),
    CONSTRAINT chk_comment_reply CHECK ((ISNULL(root_comment_id) AND ISNULL(reply_to_comment_id))
        OR (NOT ISNULL(root_comment_id) AND NOT ISNULL(reply_to_comment_id))),
    CONSTRAINT chk_comment_content CHECK (CHAR_LENGTH(TRIM(content)) > 0 OR NOT ISNULL(media_id))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子评论与回复，按顶层评论归组并保留实际回复对象';

CREATE TABLE post_like (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子点赞关系主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '被点赞帖子主键',
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '点赞用户主键',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_post_like_post_user (post_id, user_id),
    KEY idx_post_like_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='当前生效的帖子点赞关系，取消时删除对应记录';

CREATE TABLE comment_like (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '评论点赞关系主键',
    comment_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '被点赞评论主键',
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '点赞用户主键',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_comment_like_comment_user (comment_id, user_id),
    KEY idx_comment_like_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='当前生效的评论点赞关系，取消时删除对应记录';

CREATE TABLE post_favorite (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子收藏关系主键',
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '收藏用户主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '被收藏帖子主键',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_favorite_user_post (user_id, post_id),
    KEY idx_favorite_recent (user_id, create_time DESC, id DESC),
    KEY idx_favorite_post_id (post_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='当前生效的帖子收藏关系';

CREATE TABLE notification (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '站内通知主键',
    recipient_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '接收用户主键',
    actor_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '触发用户主键',
    event_type VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '事件类型：like 点赞，comment 评论或回复',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '通知所属帖子主键',
    comment_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '新评论或被点赞评论主键，帖子点赞时为空',
    preview VARCHAR(500) NOT NULL DEFAULT '' COMMENT '通知摘要快照',
    read_time DATETIME(6) NULL COMMENT '标记已读时间，空表示未读',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    KEY idx_notification_inbox (recipient_id, event_type, create_time DESC, id DESC),
    KEY idx_notification_unread (recipient_id, read_time, event_type),
    KEY idx_notification_retract (recipient_id, event_type, actor_id, post_id, comment_id),
    KEY idx_notification_actor_id (actor_id),
    KEY idx_notification_post_comment (post_id, comment_id),
    CONSTRAINT chk_notification_event CHECK (event_type = 'like' OR (event_type = 'comment' AND NOT ISNULL(comment_id)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内互动通知及已读状态';

CREATE TABLE post_report (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子举报主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '被举报帖子主键',
    reporter_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '举报用户主键',
    reason_type VARCHAR(30) NOT NULL COMMENT '举报类型',
    reason VARCHAR(200) NOT NULL COMMENT '举报描述',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_post_reporter (post_id, reporter_id),
    KEY idx_report_reporter_id (reporter_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子举报记录，同一用户对同一帖子至多提交一次';

CREATE TABLE report_media (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '举报证据关联主键',
    report_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '所属举报主键',
    media_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '证据图片文件主键',
    position_no TINYINT UNSIGNED NOT NULL COMMENT '证据展示序号，取值 1 至 3',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_media_position (report_id, position_no),
    KEY idx_report_media_media_id (media_id),
    CONSTRAINT chk_report_media_position CHECK (position_no BETWEEN 1 AND 3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='举报与有序证据图片的关联';

CREATE TABLE feedback (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '问题反馈主键',
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '提交反馈的用户主键',
    content VARCHAR(1000) NOT NULL COMMENT '反馈正文',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    KEY idx_feedback_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户提交的问题反馈';

-- 仅空开发库初始化时执行，保留原联调账号和默认欢迎帖。
INSERT INTO campus_user (user_code, nickname) VALUES
    ('student-a', '南海同学 A'), ('student-b', '南海同学 B'), ('campus', '南海华师校园墙');

INSERT INTO post (author_id, category_id, content, is_pinned)
SELECT u.id, c.id, '欢迎来到南海华师校园墙。分享校园生活、交换闲置，遇到问题也可以在这里求助。', 1
FROM campus_user u JOIN post_category c ON c.code = 'life'
WHERE u.user_code = 'campus';
