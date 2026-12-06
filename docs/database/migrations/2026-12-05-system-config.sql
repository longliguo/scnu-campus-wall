-- 先执行 2026-12-04-audit-settings.sql；保留旧表，重复迁移不覆盖已有配置。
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
INSERT INTO system_config (config_key,config_value,description)
SELECT 'audit.aliyun.enabled',IF(is_aliyun_enabled=1,'true','false'),'是否启用阿里内容审核'
FROM audit_settings WHERE id=1
ON DUPLICATE KEY UPDATE config_key=VALUES(config_key);
INSERT INTO system_config (config_key,config_value,description)
SELECT 'audit.bailian.enabled',IF(is_bailian_enabled=1,'true','false'),'是否启用百炼模型审核'
FROM audit_settings WHERE id=1
ON DUPLICATE KEY UPDATE config_key=VALUES(config_key);
INSERT INTO system_config (config_key,config_value,description) VALUES
 ('audit.aliyun.enabled','false','是否启用阿里内容审核'),
 ('audit.bailian.enabled','false','是否启用百炼模型审核')
ON DUPLICATE KEY UPDATE config_key=VALUES(config_key);
