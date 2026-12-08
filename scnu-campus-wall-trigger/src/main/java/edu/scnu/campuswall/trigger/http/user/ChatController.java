package edu.scnu.campuswall.trigger.http.user;
import edu.scnu.campuswall.api.dto.user.ChatDTO;
import edu.scnu.campuswall.api.dto.PageResponseDTO;
import edu.scnu.campuswall.cases.chat.IChatCase;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatPageVO;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
import edu.scnu.campuswall.cases.chat.model.ChatConversationView;

import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;
@RestController
@RequestMapping("/api/v1/chats")
public class ChatController {
 private final IChatCase chats; private final BearerTokenHttpResolver session;
 public ChatController(IChatCase chats,BearerTokenHttpResolver session) {this.chats=chats;this.session=session;}
 @PostMapping public ChatDTO.ConversationResponseDTO create(@RequestHeader(name="Authorization",required=false) String auth,@RequestBody ChatDTO.CreateChatRequestDTO request) {
  return conversation(chats.create(session.requireUser(auth),request.peerId()));
 }
 @GetMapping public PageResponseDTO<ChatDTO.ConversationResponseDTO> list(@RequestHeader(name="Authorization",required=false) String auth,
   @RequestParam(required=false) String cursor,@RequestParam(defaultValue="20") int size) {
  String user=session.requireUser(auth); Instant time=null; String id=null;
  if(cursor!=null) {
   String[] parts=cursor.split("\\|",-1);
   if(parts.length!=2 || !parts[1].matches("[0-9a-f-]{36}")) throw BusinessException.invalid("会话游标无效");
   try {time=Instant.parse(parts[0]);} catch(DateTimeParseException exception) {throw BusinessException.invalid("会话游标无效");}
   id=parts[1];
  }
  ChatPageVO<ChatConversationView> page=chats.list(user,time,id,size);
  return new PageResponseDTO<>(page.items().stream().map(ChatController::conversation).toList(),page.hasMore(),page.nextCursor());
 }
 @GetMapping("/unread-count") public ChatDTO.UnreadCountResponseDTO unreadCount(@RequestHeader(name="Authorization",required=false) String auth) {
  return new ChatDTO.UnreadCountResponseDTO(chats.unreadCount(session.requireUser(auth)));
 }
 @GetMapping("/{id}") public ChatDTO.ConversationResponseDTO get(@PathVariable String id,@RequestHeader(name="Authorization",required=false) String auth) {
  return conversation(chats.get(id,session.requireUser(auth)));
 }
 @GetMapping("/{id}/messages") public PageResponseDTO<ChatDTO.MessageResponseDTO> messages(@PathVariable String id,@RequestHeader(name="Authorization",required=false) String auth,
  @RequestParam(required=false) String beforeSeq,@RequestParam(required=false) String afterSeq,@RequestParam(defaultValue="30") int size) {
  ChatPageVO<ChatMessageEntity> page=chats.messages(id,session.requireUser(auth),number(beforeSeq),number(afterSeq),size);
  return new PageResponseDTO<>(page.items().stream().map(ChatController::message).toList(),page.hasMore(),page.nextCursor());
 }
 @PostMapping("/{id}/messages") public ChatDTO.MessageResponseDTO send(@PathVariable String id,@RequestHeader(name="Authorization",required=false) String auth,@RequestBody ChatDTO.SendMessageRequestDTO request) {
  return message(chats.send(id,session.requireUser(auth),request.clientMessageId(),request.content()));
 }
 @PutMapping("/{id}/read") public ChatDTO.ReadChatResponseDTO read(@PathVariable String id,@RequestHeader(name="Authorization",required=false) String auth,@RequestBody ChatDTO.ReadChatRequestDTO request) {
  String user=session.requireUser(auth); Long seq=number(request.throughSeq()); if(seq==null) throw BusinessException.invalid("已读位置不能为空");
  return new ChatDTO.ReadChatResponseDTO(Long.toString(chats.read(id,user,seq)));
 }
 private static Long number(String value) {
  if(value==null) return null;
  try {if(!value.matches("[0-9]{1,19}")) throw new NumberFormatException(); return Long.valueOf(value);}
  catch(NumberFormatException exception) {throw BusinessException.invalid("消息序号无效");}
 }
 private static ChatDTO.ConversationResponseDTO conversation(ChatConversationView view) {
  ChatSummaryVO row=view.summary();
  return new ChatDTO.ConversationResponseDTO(row.conversation().id(),view.peerId(),view.name(),view.avatar(),row.readSeq().toString(),row.peerReadSeq().toString(),row.unread(),message(row.latest()),row.activityTime());
 }
 public static ChatDTO.MessageResponseDTO message(ChatMessageEntity row) {
  return row==null?null:new ChatDTO.MessageResponseDTO(row.id(),row.conversationId(),row.seq().toString(),row.senderId(),row.clientMessageId(),row.content(),row.createdAt());
 }
}
