package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** feedback 表的完整持久化映射。 */
@Getter
@Setter
public class FeedbackPO {
    private String id;
    private String userId;
    private String content;
    private Boolean deleted;
    private String status;
    private String processedBy;
    private String processingRemark;
    private Instant createTime;
    private Instant updateTime;
}
