package edu.scnu.campuswall.domain.chat.model.entity;
import java.time.Instant;
public record ChatMessageEntity(String id, String conversationId, Long seq, String senderId,
 String clientMessageId, String content, Instant createdAt) {}
