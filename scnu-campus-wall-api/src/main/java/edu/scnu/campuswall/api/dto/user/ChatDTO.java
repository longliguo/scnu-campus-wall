package edu.scnu.campuswall.api.dto.user;
import java.time.Instant;
/** 私聊请求与响应契约分组，不作为请求实例。 */
public final class ChatDTO {
 private ChatDTO() {}
 public record UnreadCountResponseDTO(long count) {}
 public record CreateChatRequestDTO(String peerId) {}
 public record SendMessageRequestDTO(String clientMessageId,String content) {}
 public record ReadChatRequestDTO(String throughSeq) {}
 public record ReadChatResponseDTO(String throughSeq) {}
 public record MessageResponseDTO(String id,String conversationId,String seq,String senderId,String clientMessageId,String content,Instant createdAt) {}
 public record ConversationResponseDTO(String id,String peerId,String name,String avatar,String readSeq,String peerReadSeq,long unread,MessageResponseDTO latest,Instant activityTime) {}
}
