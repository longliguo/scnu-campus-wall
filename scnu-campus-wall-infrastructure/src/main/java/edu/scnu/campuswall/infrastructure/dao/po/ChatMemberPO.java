package edu.scnu.campuswall.infrastructure.dao.po;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
/** 聊天表完整字段映射。 */
@Getter
@Setter
public class ChatMemberPO {
 private String id;
 private String conversationId;
 private String userId;
 private Long lastReadSeq;
 private String lastMessageId;
 private Instant lastMessageTime;
 private Instant createTime;
 private Instant updateTime;
}
