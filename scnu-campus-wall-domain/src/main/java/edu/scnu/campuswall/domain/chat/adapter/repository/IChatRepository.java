package edu.scnu.campuswall.domain.chat.adapter.repository;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import java.time.Instant;
import java.util.List;
public interface IChatRepository {
 ChatConversationAggregate create(String first, String second);
 ChatConversationAggregate get(String id, boolean lock);
 ChatMessageEntity findRetry(String sender, String clientId);
 ChatMessageEntity append(ChatConversationAggregate chat, String sender, String clientId, String content);
 List<ChatMessageEntity> messages(String chat, Long before, Long after, int limit);
 List<ChatSummaryVO> summaries(String user, Instant time, String id, int limit);
 long unreadCount(String user);
 long markRead(String chat, String user, long seq);
 ChatSummaryVO summary(String chat, String user);
}
