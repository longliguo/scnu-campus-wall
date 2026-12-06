
-- 新提交保存审核快照；存量正式内容按维护者决定默认通过。
CREATE TABLE IF NOT EXISTS content_audit (
 id varchar(64) NOT NULL COMMENT '审核ID',
 scene varchar(16) NOT NULL COMMENT 'POST COMMENT PROFILE',
 author_id varchar(64) NOT NULL COMMENT '用户code',
 text longtext NOT NULL COMMENT '送审文本',
 images_json json NOT NULL COMMENT '媒体ID数组',
 payload json NOT NULL COMMENT '完整提交参数',
 status varchar(16) NOT NULL COMMENT 'PENDING:等待人工审核; APPROVED:审核通过; REJECTED:审核拒绝',
 reason varchar(1000) DEFAULT NULL COMMENT '审核原因',
 resource_id varchar(64) DEFAULT NULL COMMENT '正式资源ID',
 rule_version int NOT NULL COMMENT '规则版本',
 content_hash varchar(64) NOT NULL COMMENT '内容摘要',
 create_time datetime(3) NOT NULL COMMENT '提交时间',
 update_time datetime(3) NOT NULL COMMENT '更新时间',
 is_deleted tinyint(1) NOT NULL DEFAULT 0 COMMENT '旧版未落库帖子稿件是否已删除',
 PRIMARY KEY (id),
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
