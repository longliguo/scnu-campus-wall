package edu.scnu.campuswall.infrastructure.dao.po;
@lombok.Getter
@lombok.Setter
public class AuditConclusionPO {
 private String id;
 private String scene;
 private String contentHash;
 private Integer policyVersion;
 private String status;
 private String reason;
 private String source;
 private Boolean enabled;
 private java.time.Instant expiresAt;
 private java.time.Instant createTime;
 private java.time.Instant updateTime;
}
