package edu.scnu.campuswall.infrastructure.dao.po;
@lombok.Getter
@lombok.Setter
public class AuditTemplatePO {
 private String id;
 private String name;
 private String requiredParts;
 private Boolean enabled;
 private String source;
 private java.time.Instant createTime;
 private java.time.Instant updateTime;
}
