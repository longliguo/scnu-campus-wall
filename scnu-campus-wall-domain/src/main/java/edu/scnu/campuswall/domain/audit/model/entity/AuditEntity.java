package edu.scnu.campuswall.domain.audit.model.entity;

import java.time.Instant;

/** 一次提交的不可变审核快照；JSON字段由用例层序列化。 */
public record AuditEntity(
    String id,
    String scene,
    String authorId,
    String text,
    String imagesJson,
    String payload,
    String status,
    String reason,
    String resourceId,
    Integer ruleVersion,
    String contentHash,
    Instant createTime,
    Instant updateTime,
    String source) {
    public AuditEntity(String id, String scene, String authorId, String text, String imagesJson, String payload,
            String status, String reason, String resourceId, Integer ruleVersion, String contentHash,
            Instant createTime, Instant updateTime) {
        this(id, scene, authorId, text, imagesJson, payload, status, reason, resourceId, ruleVersion, contentHash, createTime, updateTime, null);
    }
}
