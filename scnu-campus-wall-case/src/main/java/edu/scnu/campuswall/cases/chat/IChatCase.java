package edu.scnu.campuswall.cases.chat;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatPageVO;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import java.time.Instant;
import edu.scnu.campuswall.cases.chat.model.ChatConversationView;
public interface IChatCase {
 ChatConversationView create(String user,String peer);
 ChatConversationView get(String id,String user);
 ChatPageVO<ChatConversationView> list(String user,Instant time,String id,int size);
 ChatPageVO<ChatMessageEntity> messages(String id,String user,Long before,Long after,int size);
 ChatMessageEntity send(String id,String user,String clientId,String content);
 long unreadCount(String user);
 long read(String id,String user,long seq);
}
