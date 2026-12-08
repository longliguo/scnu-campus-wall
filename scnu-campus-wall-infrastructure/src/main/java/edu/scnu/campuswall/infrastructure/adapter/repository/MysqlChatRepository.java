package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.chat.adapter.repository.IChatRepository;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import edu.scnu.campuswall.infrastructure.dao.IChatDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.po.ChatConversationPO;
import edu.scnu.campuswall.infrastructure.dao.po.ChatMemberPO;
import edu.scnu.campuswall.infrastructure.dao.po.ChatMessagePO;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class MysqlChatRepository implements IChatRepository {
 private final IChatDao dao;
 private final IProfileDao profiles;
 public MysqlChatRepository(IChatDao dao, IProfileDao profiles) { this.dao=dao; this.profiles=profiles; }
 private String user(String code) {
  String id=profiles.getUserIdByCode(code);
  if (id==null) throw BusinessException.missing("用户不存在");
  return id;
 }
 private Map<String,String> codes(List<String> ids) {
  Map<String,String> result=new HashMap<>();
  if (!ids.isEmpty()) for (CampusUserPO row:profiles.listUsersByIds(ids)) result.put(row.getId(),row.getUserCode());
  return result;
 }
 private ChatConversationAggregate conversation(ChatConversationPO row, Map<String,String> codes) {
  return new ChatConversationAggregate(row.getId(), codes.get(row.getFirstUserId()), codes.get(row.getSecondUserId()),row.getLastSeq());
 }
 private ChatMessageEntity message(ChatMessagePO row, Map<String,String> codes) {
  return row==null?null:new ChatMessageEntity(row.getId(),row.getConversationId(),row.getSeqNo(),codes.get(row.getSenderId()),row.getClientMessageId(),row.getContent(),row.getCreateTime());
 }
 public ChatConversationAggregate create(String first,String second) {
  ChatConversationPO row=new ChatConversationPO();
  row.setId(UUID.randomUUID().toString()); row.setFirstUserId(user(first)); row.setSecondUserId(user(second));
  dao.insertConversation(row);
  row=dao.getConversationByPair(row.getFirstUserId(),row.getSecondUserId());
  for (String member:List.of(row.getFirstUserId(),row.getSecondUserId())) {
   ChatMemberPO entry=new ChatMemberPO(); entry.setId(UUID.randomUUID().toString()); entry.setConversationId(row.getId()); entry.setUserId(member);
   entry.setLastMessageTime(row.getCreateTime()); dao.insertMember(entry);
  }
  return new ChatConversationAggregate(row.getId(),first,second,row.getLastSeq());
 }
 public ChatConversationAggregate get(String id,boolean lock) {
  ChatConversationPO row=dao.getConversationById(id,lock);
  return row==null?null:conversation(row,codes(List.of(row.getFirstUserId(),row.getSecondUserId())));
 }
 public ChatMessageEntity findRetry(String sender,String clientId) {
  ChatMessagePO row=dao.getMessageByClientId(user(sender),clientId);
  return row==null?null:message(row,Map.of(row.getSenderId(),sender));
 }
 public ChatMessageEntity append(ChatConversationAggregate chat,String sender,String clientId,String content) {
  ChatMessagePO row=new ChatMessagePO();
  row.setId(UUID.randomUUID().toString()); row.setConversationId(chat.id()); row.setSeqNo(chat.lastSeq()+1);
  row.setSenderId(user(sender)); row.setClientMessageId(clientId); row.setContent(content);
  row.setCreateTime(Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS)); row.setUpdateTime(row.getCreateTime());
  dao.insertMessage(row); dao.updateConversationSeq(chat.id(),row.getSeqNo());
  dao.updateMemberSummary(chat.id(),row.getId(),row.getCreateTime());
  return message(row,Map.of(row.getSenderId(),sender));
 }
 public List<ChatMessageEntity> messages(String chat,Long before,Long after,int limit) {
  List<ChatMessagePO> rows=dao.listMessages(chat,before,after,limit);
  Map<String,String> actors=codes(rows.stream().map(ChatMessagePO::getSenderId).distinct().toList());
  return rows.stream().map((ChatMessagePO row)->message(row,actors)).toList();
 }
 public List<ChatSummaryVO> summaries(String viewer,Instant time,String id,int limit) {
  String viewerId=user(viewer);
  List<ChatMemberPO> page=dao.listMembersByUser(viewerId,time,id,limit);
  return assemble(viewerId,page);
 }
 public ChatSummaryVO summary(String chat,String viewer) {
  String viewerId=user(viewer);
  List<ChatMemberPO> page=dao.listMembersByConversationIds(List.of(chat)).stream().filter((ChatMemberPO row)->viewerId.equals(row.getUserId())).toList();
  return assemble(viewerId,page).get(0);
 }
 private List<ChatSummaryVO> assemble(String viewerId,List<ChatMemberPO> page) {
  if (page.isEmpty()) return List.of();
  List<String> ids=page.stream().map(ChatMemberPO::getConversationId).toList();
  Map<String,ChatConversationPO> chats=dao.listConversationsByIds(ids).stream().collect(Collectors.toMap(ChatConversationPO::getId,Function.identity()));
  List<ChatMemberPO> members=dao.listMembersByConversationIds(ids);
  Map<String,ChatMemberPO> peers=members.stream().filter((ChatMemberPO row)->!row.getUserId().equals(viewerId)).collect(Collectors.toMap(ChatMemberPO::getConversationId,Function.identity()));
  Map<String,String> actors=codes(members.stream().map(ChatMemberPO::getUserId).distinct().toList());
  List<String> messageIds=page.stream().map(ChatMemberPO::getLastMessageId).filter(java.util.Objects::nonNull).toList();
  Map<String,ChatMessagePO> latest=messageIds.isEmpty()?Map.of():dao.listMessagesByIds(messageIds).stream().collect(Collectors.toMap(ChatMessagePO::getId,Function.identity()));
  List<Long> counts=dao.listUnreadCounts(viewerId,ids);
  List<String> sortedIds=ids.stream().sorted().toList();
  Map<String,Long> unread=new HashMap<>();
  for (int index=0;index<sortedIds.size();index++) unread.put(sortedIds.get(index),counts.get(index));
  List<ChatSummaryVO> result=new ArrayList<>();
  for (ChatMemberPO member:page) result.add(new ChatSummaryVO(conversation(chats.get(member.getConversationId()),actors),
   member.getLastReadSeq(),peers.get(member.getConversationId()).getLastReadSeq(),unread.get(member.getConversationId()),
   message(member.getLastMessageId()==null?null:latest.get(member.getLastMessageId()),actors),member.getLastMessageTime()));
  return result;
 }
 public long markRead(String chat,String viewer,long seq) {
  String viewerId=user(viewer); dao.updateMemberRead(chat,viewerId,seq);
  return dao.listMembersByConversationIds(List.of(chat)).stream().filter((ChatMemberPO row)->row.getUserId().equals(viewerId)).findFirst().orElseThrow().getLastReadSeq();
 }
 public long unreadCount(String user) {return dao.countUnreadMessagesByUser(user(user));}
}
