-- 南海华师校园墙：MySQL 8.0.16+ 初始化脚本，仅用于空 schema。
-- 连接统一使用 UTC；对外标识和内部主键分别映射。
-- 建表参考：阿里巴巴《Java 开发手册（黄山版）》MySQL 数据库章节。
-- 主键使用 MySQL 固定名称 PRIMARY；业务唯一索引使用 uk_，普通索引使用 idx_。
-- 关联完整性由应用校验。时间排序以 UUID 作同时间的稳定次序。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET time_zone = '+00:00';

CREATE TABLE admin_user (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '管理员主键',
    username VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '管理员登录名',
    password_hash VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'BCrypt 密码摘要',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='独立后台管理员账号';

CREATE TABLE campus_user (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '用户内部主键',
    user_code VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外用户标识，兼容现有字符串账号',
    is_banned TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否封禁：0 否，1 是',
    nickname VARCHAR(24) NOT NULL COMMENT '用户显示昵称',
    avatar_media_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '头像文件主键，空表示使用默认头像',
    verification_status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'unverified' COMMENT '校园认证状态：unverified 未认证，verified 已认证',
    campus_role VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '已认证身份：student 在校生，freshman 新生，alumni 校友；未认证为空',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_code (user_code),
    KEY idx_user_moderation (is_deleted, create_time DESC, id DESC),
    KEY idx_user_avatar_media_id (avatar_media_id)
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
    KEY idx_media_owner_id (owner_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='MinIO 媒体对象元数据，不存二进制正文和签名链接';

CREATE TABLE post_category (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子分类内部主键',
    code VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '对外稳定分类代码',
    label VARCHAR(24) NOT NULL COMMENT '分类展示名称',
    sort_order SMALLINT UNSIGNED NOT NULL COMMENT '展示顺序，值越小越靠前',
    is_publishable TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '用户是否可发布：0 否，1 是',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_category_code (code)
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
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是',
    view_count BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '累计浏览次数，供热榜排序',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    KEY idx_post_feed (is_deleted, is_pinned DESC, pin_order DESC, create_time DESC, id DESC),
    KEY idx_post_hot (is_deleted, view_count DESC, create_time DESC, id DESC),
    KEY idx_post_category_feed (category_id, is_deleted, is_pinned DESC, pin_order DESC, create_time DESC, id DESC),
    KEY idx_post_author_feed (author_id, is_deleted, is_pinned DESC, pin_order DESC, create_time DESC, id DESC)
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
    KEY idx_task_type_status_id (task_type, status, id)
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
    KEY idx_post_media_media_id (media_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='帖子与有序图片的关联';

CREATE TABLE post_comment (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '评论主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '所属帖子主键',
    author_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '评论作者主键',
    root_comment_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '顶层评论主键，顶层评论自身为空',
    reply_to_comment_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '实际回复目标主键，顶层评论为空',
    content VARCHAR(500) NOT NULL DEFAULT '' COMMENT '评论正文，纯图片评论可为空字符串',
    media_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '可选单张评论图片主键',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_comment_post_id (post_id, id),
    KEY idx_comment_thread (post_id, root_comment_id, is_deleted, create_time, id),
    KEY idx_comment_reply_target (post_id, reply_to_comment_id),
    KEY idx_comment_author_id (author_id, is_deleted, post_id, id),
    KEY idx_comment_media_id (media_id)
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
    KEY idx_notification_post_comment (post_id, comment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内互动通知及已读状态';

CREATE TABLE post_report (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '帖子举报主键',
    post_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '被举报帖子主键',
    reporter_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '举报用户主键',
    reason_type VARCHAR(30) NOT NULL COMMENT '举报类型',
    reason VARCHAR(200) NOT NULL COMMENT '举报描述',
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'pending' COMMENT '处理状态：pending 待处理，accepted 成立，rejected 驳回',
    processed_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '处理管理员主键',
    processed_at DATETIME(6) NULL COMMENT '处理时间',
    processing_reason VARCHAR(200) NULL COMMENT '管理员处理原因',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_post_reporter (post_id, reporter_id),
    KEY idx_report_moderation (is_deleted, status, create_time DESC, id DESC),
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
    KEY idx_report_media_media_id (media_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='举报与有序证据图片的关联';

CREATE TABLE feedback (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '问题反馈主键',
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '提交反馈的用户主键',
    content VARCHAR(1000) NOT NULL COMMENT '反馈正文',
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'pending' COMMENT '处理状态：pending 待处理，processed 已处理',
    processed_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '处理管理员主键',
    processing_remark VARCHAR(200) NULL COMMENT '处理备注',
    is_deleted TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '是否删除：0 否，1 是',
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

-- 新提交保存审核快照；存量正式内容按维护者决定默认通过。
CREATE TABLE IF NOT EXISTS content_audit (
 id varchar(64) NOT NULL COMMENT '审核ID',
 scene varchar(16) NOT NULL COMMENT 'POST COMMENT PROFILE',
 author_id varchar(64) NOT NULL COMMENT '用户code',
 text longtext NOT NULL COMMENT '送审文本',
 images_json json NOT NULL COMMENT '媒体ID数组',
 payload json NOT NULL COMMENT '完整提交参数',
 status varchar(16) NOT NULL COMMENT 'WAITING:等待机器审核; PROCESSING:机器审核中; PENDING:等待人工审核; APPROVED:审核通过; REJECTED:审核拒绝; ERROR:审核执行失败',
 attempt_count int NOT NULL DEFAULT 0 COMMENT '审核执行次数',
 next_attempt_time datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '下次执行时间；审核中表示领取截止时间',
 claim_token varchar(36) DEFAULT NULL COMMENT '当前领取令牌',
 source varchar(32) DEFAULT NULL COMMENT '审核来源 PROHIBITED_PHRASE:违禁词表; ADVERTISING_TEMPLATE:广告模板; HISTORY:历史结论; BAILIAN:百炼模型; ALIYUN:阿里云内容服务; MANUAL:人工; NULL:尚无判定或历史未知',
 reason varchar(1000) DEFAULT NULL COMMENT '审核原因',
 resource_id varchar(64) DEFAULT NULL COMMENT '正式资源ID',
 rule_version int NOT NULL COMMENT '规则版本',
 content_hash varchar(64) NOT NULL COMMENT '内容摘要',
 create_time datetime(3) NOT NULL COMMENT '提交时间',
 update_time datetime(3) NOT NULL COMMENT '更新时间',
 is_deleted tinyint(1) NOT NULL DEFAULT 0 COMMENT '旧版未落库帖子稿件是否已删除',
 PRIMARY KEY (id),
 KEY idx_audit_scan (scene,status,next_attempt_time,id),
 KEY idx_audit_resource (scene,resource_id,status),
 KEY idx_audit_author_time (author_id,create_time,id),
 KEY idx_audit_status_time (status,create_time,id),
 KEY idx_audit_author_status_time (author_id,status,create_time,id),
 KEY idx_audit_history (scene,content_hash,rule_version,status,update_time,id),
 KEY idx_audit_duplicate (author_id,scene,content_hash,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='内容审核快照';

START TRANSACTION;
-- 仅已存在且可见的正式文本生成通过样本；与完整提交审核使用不同scene，防止错误复用。
INSERT INTO content_audit (id,scene,author_id,text,images_json,payload,status,reason,resource_id,rule_version,content_hash,create_time,update_time) SELECT CONCAT('legacy-TEXT_POST-',t.id),'TEXT_POST',u.user_code,t.content,JSON_ARRAY(),JSON_OBJECT('legacy',true),'APPROVED','存量正式文本',t.id,1,SHA2(t.content,256),t.create_time,t.update_time FROM post AS t JOIN campus_user AS u ON u.id=t.author_id WHERE t.is_deleted=0 AND NOT EXISTS (SELECT 1 FROM content_audit AS marker WHERE marker.id='legacy-audit-v1') AND NOT EXISTS (SELECT 1 FROM content_audit AS a WHERE a.id=CONCAT('legacy-TEXT_POST-',t.id));
INSERT INTO content_audit (id,scene,author_id,text,images_json,payload,status,reason,resource_id,rule_version,content_hash,create_time,update_time) SELECT CONCAT('legacy-TEXT_COMMENT-',t.id),'TEXT_COMMENT',u.user_code,t.content,JSON_ARRAY(),JSON_OBJECT('legacy',true),'APPROVED','存量正式文本',t.id,1,SHA2(t.content,256),t.create_time,t.update_time FROM post_comment AS t JOIN campus_user AS u ON u.id=t.author_id WHERE t.is_deleted=0 AND NOT EXISTS (SELECT 1 FROM content_audit AS marker WHERE marker.id='legacy-audit-v1') AND NOT EXISTS (SELECT 1 FROM content_audit AS a WHERE a.id=CONCAT('legacy-TEXT_COMMENT-',t.id));
INSERT INTO content_audit (id,scene,author_id,text,images_json,payload,status,reason,resource_id,rule_version,content_hash,create_time,update_time) SELECT CONCAT('legacy-TEXT_PROFILE-',t.id),'TEXT_PROFILE',t.user_code,t.nickname,JSON_ARRAY(),JSON_OBJECT('legacy',true),'APPROVED','存量正式文本',t.id,1,SHA2(t.nickname,256),t.create_time,t.update_time FROM campus_user AS t WHERE t.is_deleted=0 AND NOT EXISTS (SELECT 1 FROM content_audit AS marker WHERE marker.id='legacy-audit-v1') AND NOT EXISTS (SELECT 1 FROM content_audit AS a WHERE a.id=CONCAT('legacy-TEXT_PROFILE-',t.id));

INSERT INTO content_audit (id,scene,author_id,text,images_json,payload,status,reason,resource_id,rule_version,content_hash,create_time,update_time)
SELECT 'legacy-audit-v1','MIGRATION','system','',JSON_ARRAY(),JSON_ARRAY(),'APPROVED','存量审核迁移标记',NULL,1,SHA2('legacy-audit-v1',256),UTC_TIMESTAMP(3),UTC_TIMESTAMP(3)
WHERE NOT EXISTS (SELECT 1 FROM content_audit AS marker WHERE marker.id='legacy-audit-v1');
COMMIT;

-- 内容审核规则与可复用结论；仅新增表，不迁移旧帖审核结果。
SET NAMES utf8mb4 COLLATE utf8mb4_0900_ai_ci;
SET time_zone = '+00:00';

CREATE TABLE IF NOT EXISTS audit_prohibited_phrase (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '违规词组内部主键',
    phrase VARCHAR(255) COLLATE utf8mb4_bin NOT NULL COMMENT '已规范化的明确违规词组，按二进制比较以匹配内存检测语义',
    category VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '违规分类：ABUSE 辱骂，SEXUAL 色情，ILLEGAL_TRADE 违禁交易，ILLEGAL_SERVICE 非法服务，GAMBLING_PROMOTION 赌博推广，EXTREMISM 极端主义',
    is_enabled TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用：0 否，1 是',
    source VARCHAR(255) NOT NULL COMMENT '词条来源，记录上游词库或平台维护来源',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_audit_phrase (phrase)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='明确违规词组，命中即拒绝';

CREATE TABLE IF NOT EXISTS audit_advertising_template (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '违规广告模板内部主键',
    name VARCHAR(100) NOT NULL COMMENT '明确违规广告模板名称',
    required_parts JSON NOT NULL COMMENT '必需片段的非空字符串数组，全部命中才拒绝',
    is_enabled TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用：0 否，1 是',
    source VARCHAR(255) NOT NULL COMMENT '模板来源，记录维护依据',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_audit_template_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='明确违规广告组合模板';

CREATE TABLE IF NOT EXISTS audit_conclusion (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '可复用审核结论内部主键',
    scene VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '审核场景：POST 帖子，COMMENT 评论，PROFILE 资料',
    content_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '完整送审快照的 SHA-256 十六进制摘要，含正文、图片摘要及必要上下文',
    policy_version INT UNSIGNED NOT NULL COMMENT '高成本审核策略版本，用于隔离旧标准下的结论',
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '最终结论：APPROVED:审核通过; REJECTED:审核拒绝',
    reason VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '审核原因，不保存敏感数据和服务原始响应',
    source VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '结论来源：MANUAL 人工；后续服务或模型使用明确来源标识',
    is_enabled TINYINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '是否启用：0 否，1 是',
    expires_at DATETIME(6) NOT NULL COMMENT '结论失效时间，人工结论默认自判定起有效 30 天',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_audit_conclusion_scene_hash_policy (scene, content_hash, policy_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='高成本审核的可复用最终结论，不保存规则命中和待定结果';

CREATE TABLE IF NOT EXISTS system_config (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '配置ID',
    config_key VARCHAR(100) NOT NULL COMMENT '配置键，由服务端定义',
    config_value VARCHAR(1000) NOT NULL COMMENT '配置值，由对应业务校验',
    description VARCHAR(255) NOT NULL DEFAULT '' COMMENT '配置说明',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_system_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统运行配置，不存储服务密钥';
INSERT INTO system_config (config_key,config_value,description) VALUES
 ('audit.aliyun.enabled','false','是否启用阿里内容审核'),
 ('audit.bailian.enabled','false','是否启用百炼模型审核')
ON DUPLICATE KEY UPDATE config_key=VALUES(config_key);

-- 私聊建表：仅用于尚未创建聊天表的数据库，不修改已有表。
-- 连接统一使用 UTC；关联完整性由应用维护。
CREATE TABLE IF NOT EXISTS chat_conversation (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '私聊会话主键',
    first_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '参与用户一主键',
    second_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '参与用户二主键',
    last_seq BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '最新消息序号，0 表示无消息',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_participants (first_user_id, second_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='私聊会话';

CREATE TABLE IF NOT EXISTS chat_member (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '会话成员记录主键',
    conversation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '所属私聊会话主键',
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '成员用户主键',
    last_read_seq BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '已读消息序号，0 表示未读',
    last_message_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL COMMENT '最新消息主键，无消息时为空',
    last_message_time DATETIME(6) NOT NULL COMMENT '会话排序时间，初始为创建时间',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_member (conversation_id, user_id),
    KEY idx_chat_member_page (user_id, last_message_time, conversation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='私聊成员';

CREATE TABLE IF NOT EXISTS chat_message (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT (BIN_TO_UUID(UNHEX(CONCAT(HEX(RANDOM_BYTES(6)), '4', RIGHT(HEX(RANDOM_BYTES(2)), 3), ELT(1 + MOD(ORD(RANDOM_BYTES(1)), 4), '8', '9', 'A', 'B'), RIGHT(HEX(RANDOM_BYTES(8)), 15))))) COMMENT '私聊消息主键',
    conversation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '所属私聊会话主键',
    seq_no BIGINT UNSIGNED NOT NULL COMMENT '会话消息序号，从 1 开始',
    sender_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '发送用户主键',
    client_message_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '客户端消息编号，用于重试去重',
    content VARCHAR(500) NOT NULL COMMENT '消息正文，最多 500 字符',
    create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后修改时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_chat_message_seq (conversation_id, seq_no),
    UNIQUE KEY uk_chat_message_retry (sender_id, client_message_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='私聊消息';
