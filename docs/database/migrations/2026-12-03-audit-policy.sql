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
