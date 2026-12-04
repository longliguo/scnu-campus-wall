-- 旧记录来源无法可靠还原，保留 NULL；不根据原因文本猜测来源。
ALTER TABLE content_audit
 ADD COLUMN source varchar(32) DEFAULT NULL COMMENT '审核来源 PROHIBITED_PHRASE:违禁词表; ADVERTISING_TEMPLATE:广告模板; HISTORY:历史结论; BAILIAN:百炼模型; ALIYUN:阿里云内容服务; MANUAL:人工; NULL:尚无判定或历史未知' AFTER status,
 MODIFY COLUMN status varchar(16) NOT NULL COMMENT 'WAITING:等待机器审核; PROCESSING:机器审核中; PENDING:等待人工审核; APPROVED:审核通过; REJECTED:审核拒绝; ERROR:审核执行失败';

ALTER TABLE audit_conclusion
 MODIFY COLUMN status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '最终结论 APPROVED:审核通过; REJECTED:审核拒绝';
