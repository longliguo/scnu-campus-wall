package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** post_report 表的完整持久化映射。 */
@Getter
@Setter
public class ReportPO {
    private String id;
    private String postId;
    private String reporterId;
    private String reasonType;
    private String reason;
    private Boolean deleted;
    private String status;
    private String processedBy;
    private Instant processedAt;
    private String processingReason;
    private Instant createTime;
    private Instant updateTime;
}
