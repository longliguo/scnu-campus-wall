package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 通知和发送者标识的读取结果。 */
@Getter
@Setter
public class NotificationPO {
    private String id;
    private String eventType;
    private String postId;
    private String commentId;
    private String preview;
    private Instant createTime;
    private String userCode;
}
