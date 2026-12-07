-- 一对一聊天；无外键、CHECK 或级联。
CREATE TABLE IF NOT EXISTS chat_conversation (
 id VARCHAR(36) NOT NULL,
 first_user_id VARCHAR(36) NOT NULL,
 second_user_id VARCHAR(36) NOT NULL,
 last_seq BIGINT NOT NULL DEFAULT 0,
 create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 PRIMARY KEY (id),
 UNIQUE KEY uk_chat_participants (first_user_id,second_user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS chat_member (
 id VARCHAR(36) NOT NULL,
 conversation_id VARCHAR(36) NOT NULL,
 user_id VARCHAR(36) NOT NULL,
 last_read_seq BIGINT NOT NULL DEFAULT 0,
 last_message_id VARCHAR(36) NULL,
 last_message_time DATETIME(6) NOT NULL,
 create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 PRIMARY KEY (id),
 UNIQUE KEY uk_chat_member (conversation_id,user_id),
 KEY idx_chat_member_page (user_id,last_message_time,conversation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS chat_message (
 id VARCHAR(36) NOT NULL,
 conversation_id VARCHAR(36) NOT NULL,
 seq_no BIGINT NOT NULL,
 sender_id VARCHAR(36) NOT NULL,
 client_message_id VARCHAR(36) NOT NULL,
 content VARCHAR(500) NOT NULL,
 create_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 update_time DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 PRIMARY KEY (id),
 UNIQUE KEY uk_chat_message_seq (conversation_id,seq_no),
 UNIQUE KEY uk_chat_message_retry (sender_id,client_message_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
