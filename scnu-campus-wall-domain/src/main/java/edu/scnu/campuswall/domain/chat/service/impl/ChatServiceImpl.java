package edu.scnu.campuswall.domain.chat.service.impl;
import edu.scnu.campuswall.domain.chat.service.IChatService;
import edu.scnu.campuswall.domain.chat.adapter.repository.IChatRepository;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatPageVO;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
@Service
public class ChatServiceImpl implements IChatService {
 private final IChatRepository repository;
 public ChatServiceImpl(IChatRepository repository) { this.repository = repository; }
 public ChatConversationAggregate create(String user, String peer) {
  if (user.equals(peer)) throw BusinessException.invalid("不能给自己发私信");
  return user.compareTo(peer) < 0 ? repository.create(user, peer) : repository.create(peer, user);
 }
 public ChatConversationAggregate get(String id, String user, boolean lock) {
  ChatConversationAggregate chat = repository.get(id, lock);
  if (chat == null) throw BusinessException.missing("会话不存在");
  chat.peer(user); return chat;
 }
 public ChatMessageEntity send(String id, String user, String clientId, String content) {
  String text = ChatConversationAggregate.content(content);
  String retryId = ChatConversationAggregate.clientId(clientId);
  ChatConversationAggregate chat = get(id, user, true);
  ChatMessageEntity previous = repository.findRetry(user, retryId);
  if (previous != null) {
   if (!previous.conversationId().equals(id) || !previous.content().equals(text))
    throw BusinessException.invalid("消息编号已用于其他内容");
   return previous;
  }
  return repository.append(chat, user, retryId, text);
 }
 public ChatPageVO<ChatMessageEntity> messages(String id, String user, Long before, Long after, int size) {
  get(id, user, false);
  if (size < 1 || size > 100 || (before != null && before <= 0) || (after != null && after < 0)
    || (before != null && after != null)) throw BusinessException.invalid("消息分页参数无效");
  List<ChatMessageEntity> rows = repository.messages(id, before, after, size + 1);
  boolean more = rows.size() > size;
  List<ChatMessageEntity> selected = new ArrayList<>(rows.subList(0, Math.min(size, rows.size())));
  String cursor = more ? selected.get(selected.size() - 1).seq().toString() : null;
  if (after == null) Collections.reverse(selected);
  return new ChatPageVO<>(selected, more, cursor);
 }
 public ChatPageVO<ChatSummaryVO> list(String user, Instant time, String id, int size) {
  if (size < 1 || size > 50) throw BusinessException.invalid("会话分页参数无效");
  List<ChatSummaryVO> rows = repository.summaries(user, time, id, size + 1);
  boolean more = rows.size() > size;
  List<ChatSummaryVO> selected = rows.subList(0, Math.min(size, rows.size()));
  ChatSummaryVO last = selected.isEmpty() ? null : selected.get(selected.size() - 1);
  return new ChatPageVO<>(selected, more, more ? last.activityTime() + "|" + last.conversation().id() : null);
 }
 public long read(String id, String user, long seq) {
  ChatConversationAggregate chat = get(id, user, true);
  return repository.markRead(id, user, chat.readPosition(user, seq));
 }
 public ChatSummaryVO summary(String id, String user) {
  get(id,user,false);
  return repository.summary(id,user);
 }
 public long unreadCount(String user) {return repository.unreadCount(user);}
}
