package edu.scnu.campuswall.test.support;
import edu.scnu.campuswall.domain.chat.adapter.repository.IChatRepository;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import java.time.Instant;
import java.util.*;
/** 只用于入口集成测试；并发和事务由真实 MySQL 验证。 */
public class MemoryChatRepository implements IChatRepository {
 private final Map<String,ChatConversationAggregate> chats=new LinkedHashMap<>();
 private final List<ChatMessageEntity> messages=new ArrayList<>();
 private final Map<String,Long> reads=new HashMap<>();
 private final Map<String,Instant> activity=new HashMap<>();
 public synchronized ChatConversationAggregate create(String first,String second) {
  for(ChatConversationAggregate chat:chats.values()) if(chat.firstUser().equals(first)&&chat.secondUser().equals(second)) return chat;
  ChatConversationAggregate chat=new ChatConversationAggregate(UUID.randomUUID().toString(),first,second,0L);
  chats.put(chat.id(),chat);activity.put(chat.id(),Instant.now());return chat;
 }
 public synchronized ChatConversationAggregate get(String id,boolean lock) {return chats.get(id);}
 public synchronized ChatMessageEntity findRetry(String sender,String client) {
  return messages.stream().filter((ChatMessageEntity row)->row.senderId().equals(sender)&&row.clientMessageId().equals(client)).findFirst().orElse(null);
 }
 public synchronized ChatMessageEntity append(ChatConversationAggregate chat,String sender,String client,String content) {
  ChatMessageEntity message=new ChatMessageEntity(UUID.randomUUID().toString(),chat.id(),chat.lastSeq()+1,sender,client,content,Instant.now());
  messages.add(message);chats.put(chat.id(),new ChatConversationAggregate(chat.id(),chat.firstUser(),chat.secondUser(),message.seq()));activity.put(chat.id(),message.createdAt());return message;
 }
 public synchronized List<ChatMessageEntity> messages(String chat,Long before,Long after,int limit) {
  Comparator<ChatMessageEntity> order=Comparator.comparing(ChatMessageEntity::seq);
  return messages.stream().filter((ChatMessageEntity row)->row.conversationId().equals(chat)&&(before==null||row.seq()<before)&&(after==null||row.seq()>after))
   .sorted(after==null?order.reversed():order).limit(limit).toList();
 }
 public synchronized List<ChatSummaryVO> summaries(String user,Instant time,String id,int limit) {
  return chats.values().stream().filter((ChatConversationAggregate chat)->chat.firstUser().equals(user)||chat.secondUser().equals(user))
   .filter((ChatConversationAggregate chat)->time==null||activity.get(chat.id()).isBefore(time)||(activity.get(chat.id()).equals(time)&&chat.id().compareTo(id)<0))
   .sorted(Comparator.comparing((ChatConversationAggregate chat)->activity.get(chat.id())).thenComparing(ChatConversationAggregate::id).reversed()).limit(limit)
   .map((ChatConversationAggregate chat)->{
    List<ChatMessageEntity> latest=messages(chat.id(),null,null,1);
    long read=reads.getOrDefault(chat.id()+user,0L);
    long unread=messages.stream().filter((ChatMessageEntity row)->row.conversationId().equals(chat.id())&&!row.senderId().equals(user)&&row.seq()>read).count();
    return new ChatSummaryVO(chat,read,reads.getOrDefault(chat.id()+chat.peer(user),0L),unread,latest.isEmpty()?null:latest.get(0),activity.get(chat.id()));
   }).toList();
 }
 public synchronized long unreadCount(String user) {return summaries(user,null,null,Integer.MAX_VALUE).stream().mapToLong(ChatSummaryVO::unread).sum();}
 public synchronized long markRead(String chat,String user,long seq) {return reads.merge(chat+user,seq,Math::max);}
 public synchronized ChatSummaryVO summary(String chat,String user) {
  return summaries(user,null,null,Integer.MAX_VALUE).stream().filter((ChatSummaryVO row)->row.conversation().id().equals(chat)).findFirst().orElseThrow();
 }
}
