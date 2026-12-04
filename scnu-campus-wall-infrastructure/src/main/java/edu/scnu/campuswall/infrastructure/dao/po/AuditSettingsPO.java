package edu.scnu.campuswall.infrastructure.dao.po;
import java.time.Instant;
import lombok.Data;
@Data
public class AuditSettingsPO {
 private Long id;
 private Boolean aliyunEnabled;
 private Boolean bailianEnabled;
 private Instant createTime;
 private Instant updateTime;
}
