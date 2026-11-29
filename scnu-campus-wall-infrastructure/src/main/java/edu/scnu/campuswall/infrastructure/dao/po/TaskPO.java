package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** task 表的完整持久化映射。 */
@Getter
@Setter
public class TaskPO {
    private Long id;
    private String taskType;
    private String businessId;
    private Integer status;
    private String errorReason;
    private Instant completeTime;
    private Instant createTime;
    private Instant updateTime;
}
