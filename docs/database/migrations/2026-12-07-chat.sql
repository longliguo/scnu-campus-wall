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
