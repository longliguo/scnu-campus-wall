package edu.scnu.campuswall.domain.chat.service;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatPageVO;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import java.time.Instant;
public interface IChatService {
 ChatConversationAggregate create(String user, String peer);
 ChatConversationAggregate get(String id, String user, boolean lock);
 ChatMessageEntity send(String id, String user, String clientId, String content);
 ChatPageVO<ChatMessageEntity> messages(String id, String user, Long before, Long after, int size);
 ChatPageVO<ChatSummaryVO> list(String user, Instant time, String id, int size);
 long unreadCount(String user);
 long read(String id, String user, long seq);
 ChatSummaryVO summary(String id, String user);
}
