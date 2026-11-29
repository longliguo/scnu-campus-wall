package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** notification 表的完整持久化映射。 */
@Getter
@Setter
public class NotificationPO {
    private String id;
    private String recipientId;
    private String actorId;
    private String eventType;
    private String postId;
    private String commentId;
    private String preview;
    private Instant readTime;
    private Instant createTime;
    private Instant updateTime;
}
