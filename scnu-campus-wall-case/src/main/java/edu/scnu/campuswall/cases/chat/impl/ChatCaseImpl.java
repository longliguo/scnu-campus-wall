package edu.scnu.campuswall.cases.chat.impl;
import edu.scnu.campuswall.cases.chat.IChatCase;
import edu.scnu.campuswall.domain.chat.service.IChatService;
import edu.scnu.campuswall.domain.chat.adapter.port.IChatPushPort;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatPageVO;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.Instant;
import edu.scnu.campuswall.cases.chat.model.ChatConversationView;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import java.util.Map;
import java.util.List;
@Service
@Transactional(isolation=Isolation.READ_COMMITTED,rollbackFor=Exception.class)
public class ChatCaseImpl implements IChatCase {
 private static final org.apache.commons.logging.Log LOG=org.apache.commons.logging.LogFactory.getLog(ChatCaseImpl.class);
 private final IChatService chats;
 private final IProfileService profiles;
 private final IChatPushPort push;
 public ChatCaseImpl(IChatService chats,IProfileService profiles,IChatPushPort push) {this.chats=chats;this.profiles=profiles;this.push=push;}
 private void lockUsers(String first,String second) {
  if (first.equals(second)) throw BusinessException.invalid("不能给自己发私信");
  String a=first.compareTo(second)<0?first:second;
  String b=first.compareTo(second)<0?second:first;
  lockUser(a,first); lockUser(b,first);
 }
 private void lockUser(String id,String actor) {
  try {profiles.lock(id).requireActive();}
  catch(BusinessException exception) {
   if(!id.equals(actor) && exception.kind()==BusinessException.Kind.UNAUTHENTICATED)
    throw BusinessException.missing("对方用户不存在");
   throw exception;
  }
 }
 public ChatConversationView create(String user,String peer) {
  if(peer==null || peer.isBlank() || peer.length()>64) throw BusinessException.invalid("对方用户无效");
  lockUsers(user,peer); ChatConversationAggregate chat=chats.create(user,peer); return view(chats.summary(chat.id(),user),user);
 }
 public ChatConversationView get(String id,String user) {return view(chats.summary(id,user),user);}
 public ChatPageVO<ChatConversationView> list(String user,Instant time,String id,int size) {
  ChatPageVO<ChatSummaryVO> page=chats.list(user,time,id,size);
  Map<String,ProfileEntity> peers=profiles.getMany(page.items().stream().map((ChatSummaryVO row)->row.conversation().peer(user)).distinct().toList());
  return new ChatPageVO<>(page.items().stream().map((ChatSummaryVO row)->view(row,user,peers)).toList(),page.hasMore(),page.nextCursor());
 }
 private ChatConversationView view(ChatSummaryVO summary,String user) {
  return view(summary,user,profiles.getMany(List.of(summary.conversation().peer(user))));
 }
 private ChatConversationView view(ChatSummaryVO summary,String user,Map<String,ProfileEntity> peers) {
  String peerId=summary.conversation().peer(user); ProfileEntity peer=peers.get(peerId);
  return new ChatConversationView(summary,peerId,peer==null?"已注销用户":peer.nickname(),peer==null?"":peer.avatar());
 }
 public ChatPageVO<ChatMessageEntity> messages(String id,String user,Long before,Long after,int size) {return chats.messages(id,user,before,after,size);}
 public ChatMessageEntity send(String id,String user,String clientId,String content) {
  ChatConversationAggregate chat=chats.get(id,user,false);
  lockUsers(user,chat.peer(user));
  ChatMessageEntity message=chats.send(id,user,clientId,content);
  afterCommit(()->push.message(chat.firstUser(),chat.secondUser(),message)); return message;
 }
 public long read(String id,String user,long seq) {
  ChatConversationAggregate chat=chats.get(id,user,false);
  long position=chats.read(id,user,seq);
  afterCommit(()->push.read(chat.firstUser(),chat.secondUser(),id,user,position)); return position;
 }
 private void afterCommit(Runnable action) {
  Runnable delivery=()->{
   try {action.run();}
   catch(RuntimeException exception) {LOG.warn("聊天推送失败，客户端将通过数据库补拉恢复");}
  };
  if(TransactionSynchronizationManager.isSynchronizationActive()) {
   TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
    @Override public void afterCommit() {delivery.run();}
   });
  } else delivery.run();
 }
 public long unreadCount(String user) {return chats.unreadCount(user);}
}
