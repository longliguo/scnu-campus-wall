package edu.scnu.campuswall.infrastructure.dao.po;
@lombok.Getter
@lombok.Setter
public class AuditPhrasePO {
 private String id;
 private String phrase;
 private String category;
 private Boolean enabled;
 private String source;
 private java.time.Instant createTime;
 private java.time.Instant updateTime;
}
