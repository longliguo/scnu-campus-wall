package edu.scnu.campuswall.infrastructure.dao.po;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
/** 聊天表完整字段映射。 */
@Getter
@Setter
public class ChatConversationPO {
 private String id;
 private String firstUserId;
 private String secondUserId;
 private Long lastSeq;
 private Instant createTime;
 private Instant updateTime;
}
