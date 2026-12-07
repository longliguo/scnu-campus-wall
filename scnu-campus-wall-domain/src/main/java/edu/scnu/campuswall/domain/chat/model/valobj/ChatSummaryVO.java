package edu.scnu.campuswall.domain.chat.model.valobj;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import java.time.Instant;
public record ChatSummaryVO(ChatConversationAggregate conversation, Long readSeq, Long peerReadSeq,
 Long unread, ChatMessageEntity latest, Instant activityTime) {}
