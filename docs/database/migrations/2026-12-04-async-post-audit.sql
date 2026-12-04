-- PENDING 保留待人工审核含义；仅新提交帖子进入 WAITING。
ALTER TABLE content_audit
 MODIFY COLUMN status varchar(16) NOT NULL COMMENT 'WAITING:等待机器审核; PROCESSING:机器审核中; PENDING:等待人工审核; APPROVED:审核通过; REJECTED:审核拒绝; ERROR:审核执行失败',
 ADD COLUMN attempt_count int NOT NULL DEFAULT 0 COMMENT '审核执行次数',
 ADD COLUMN next_attempt_time datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '下次执行时间；审核中表示领取截止时间',
 ADD COLUMN claim_token varchar(36) DEFAULT NULL COMMENT '当前领取令牌',
 ADD KEY idx_audit_scan (scene,status,next_attempt_time,id),
 ADD KEY idx_audit_resource (scene,resource_id,status);
