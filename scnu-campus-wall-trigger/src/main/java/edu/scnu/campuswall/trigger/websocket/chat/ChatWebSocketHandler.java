package edu.scnu.campuswall.trigger.websocket.chat;
import com.fasterxml.jackson.databind.JsonNode;
import edu.scnu.campuswall.cases.community.IInboxSummaryCase;
import edu.scnu.campuswall.domain.notification.model.valobj.NotificationUnreadChangedVO;
import org.springframework.transaction.event.TransactionalEventListener;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.scnu.campuswall.domain.chat.adapter.port.IChatPushPort;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.profile.service.ISessionService;
import edu.scnu.campuswall.trigger.http.user.ChatController;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
/** 单实例连接管理；数据库承担恢复，连接写入不代表已读。 */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler implements IChatPushPort {
 private static final Logger LOG=LoggerFactory.getLogger(ChatWebSocketHandler.class);
 private final ObjectMapper json;
 private final ISessionService sessions;
 private final IInboxSummaryCase inbox;
 private final Map<String,Connection> connections=new ConcurrentHashMap<>();
 private static final class Connection {
  private final WebSocketSession socket;
  private final long opened=System.currentTimeMillis();
  private volatile long active=opened;
  private volatile String user;
  private volatile String token;
  private Connection(WebSocketSession socket) {this.socket=new ConcurrentWebSocketSessionDecorator(socket,5000,65536);}
 }
 public ChatWebSocketHandler(ObjectMapper json,ISessionService sessions,IInboxSummaryCase inbox) {this.json=json;this.sessions=sessions;this.inbox=inbox;}
 @Override public void afterConnectionEstablished(WebSocketSession socket) throws IOException {
  socket.setTextMessageSizeLimit(8192);
  if(connections.size()>=2000) {socket.close(CloseStatus.POLICY_VIOLATION);return;}
  connections.put(socket.getId(),new Connection(socket));
 }
 @Override protected void handleTextMessage(WebSocketSession socket,TextMessage frame) {
  Connection connection=connections.get(socket.getId()); if(connection==null) return;
  try {
   JsonNode envelope=json.readTree(frame.getPayload());
   if(envelope==null || !envelope.isObject()) {close(connection);return;}
   String type=envelope.path("type").asText();
   if("AUTH".equals(type) && connection.user==null) {
    String token=envelope.path("data").path("token").asText();
    if(token.length()>512) {close(connection);return;}
    String user=sessions.requireUser(token);
    synchronized(connections) {
     if(connections.values().stream().filter((Connection candidate)->user.equals(candidate.user)).count()>=5) {close(connection);return;}
     connection.token=token; connection.user=user;
    }
    connection.active=System.currentTimeMillis();
    send(connection,"AUTH_OK",json.createObjectNode().put("userId",user));
    sendCounts(connection);
   } else if("PING".equals(type) && connection.user!=null) {
    sessions.requireUser(connection.token); connection.active=System.currentTimeMillis(); send(connection,"PONG",json.createObjectNode());
   } else {send(connection,"ERROR",json.createObjectNode().put("code","INVALID_COMMAND"));close(connection);}
  } catch(BusinessException exception) {
   send(connection,"ERROR",json.createObjectNode().put("code","UNAUTHENTICATED"));close(connection);
  } catch(IOException | IllegalArgumentException exception) {
   send(connection,"ERROR",json.createObjectNode().put("code","INVALID_FRAME"));close(connection);
  }
 }
 private void send(Connection connection,String type,JsonNode data) {
  try {connection.socket.sendMessage(new TextMessage(json.writeValueAsString(Map.of("type",type,"data",data))));}
  catch(IOException | RuntimeException exception) {LOG.debug("聊天推送失败，关闭连接以便补拉");close(connection);}
 }
 private void close(Connection connection) {
  connections.remove(connection.socket.getId());
  try {connection.socket.close(CloseStatus.POLICY_VIOLATION);}
  catch(IOException | RuntimeException exception) {LOG.debug("聊天连接关闭失败");}
 }
 @Scheduled(fixedDelay=5000) public void sweep() {
  long now=System.currentTimeMillis();
  for(Connection connection:connections.values()) {
   if(connection.user==null ? now-connection.opened>10000 : now-connection.active>75000) close(connection);
  }
 }
 @Override public void afterConnectionClosed(WebSocketSession socket,CloseStatus status) {connections.remove(socket.getId());}
 @Override public void handleTransportError(WebSocketSession socket,Throwable exception) {Connection connection=connections.get(socket.getId());if(connection!=null) close(connection);}
 private void publish(String first,String second,String type,JsonNode data) {
  for(Connection connection:connections.values()) if(first.equals(connection.user)||second.equals(connection.user)) {
   try {sessions.requireUser(connection.token);send(connection,type,data);}
   catch(BusinessException exception) {close(connection);}
  }
 }
 public void message(String first,String second,ChatMessageEntity message) {
  publish(first,second,"MESSAGE",json.valueToTree(ChatController.message(message)));
  publishCounts(message.senderId().equals(first)?second:first);
 }
 public void read(String first,String second,String chat,String reader,long seq) {
  publish(first,second,"READ",json.createObjectNode().put("conversationId",chat).put("readerId",reader).put("throughSeq",Long.toString(seq)));
  publishCounts(reader);
 }
 @TransactionalEventListener(fallbackExecution=true)
 public void notificationChanged(NotificationUnreadChangedVO event) {publishCounts(event.recipient());}
 private void publishCounts(String user) {
  for(Connection connection:connections.values()) if(user.equals(connection.user)) sendCounts(connection);
 }
 private void sendCounts(Connection connection) {
  // 同一连接的查询和发送串行，避免并发提交的旧快照覆盖新快照。
  synchronized(connection) {
   try {
    sessions.requireUser(connection.token);
    send(connection,"INBOX_COUNTS",json.valueToTree(inbox.counts(connection.user)));
   } catch(BusinessException exception) {close(connection);}
   catch(RuntimeException exception) {LOG.warn("未读数推送失败，关闭连接以便重连校准，异常类型={}",exception.getClass().getName());close(connection);}
  }
 }
 @jakarta.annotation.PreDestroy public void shutdown() {for(Connection connection:connections.values()) close(connection);}
}
