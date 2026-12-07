package edu.scnu.campuswall.infrastructure.dao.po;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
/** 聊天表完整字段映射。 */
@Getter
@Setter
public class ChatMessagePO {
 private String id;
 private String conversationId;
 private Long seqNo;
 private String senderId;
 private String clientMessageId;
 private String content;
 private Instant createTime;
 private Instant updateTime;
}
