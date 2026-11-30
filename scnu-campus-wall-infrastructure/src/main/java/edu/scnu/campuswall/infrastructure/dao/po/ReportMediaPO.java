package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** report_media 表的完整持久化映射。 */
@Getter
@Setter
public class ReportMediaPO {
    private String id;
    private String reportId;
    private String mediaId;
    private Integer positionNo;
    private Instant createTime;
    private Instant updateTime;
}
