package edu.scnu.campuswall.infrastructure.dao.po;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** content_audit表完整映射。 */
@Getter
@Setter
public class AuditPO {
    private String id;
    private String scene;
    private String authorId;
    private String text;
    private String imagesJson;
    private String payload;
    private String status;
    private String source;
    private String reason;
    private String resourceId;
    private Integer ruleVersion;
    private String contentHash;
    private Instant createTime;
    private Instant updateTime;
    private Integer attemptCount;
    private Instant nextAttemptTime;
    private String claimToken;
    private Boolean deleted;
}
