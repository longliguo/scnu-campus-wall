package edu.scnu.campuswall.trigger.websocket.chat;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
@Configuration
@EnableWebSocket
@EnableScheduling
@org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
public class ChatWebSocketConfig implements WebSocketConfigurer {
 private final ChatWebSocketHandler handler;
 public ChatWebSocketConfig(ChatWebSocketHandler handler) {this.handler=handler;}
 public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
  registry.addHandler(handler,"/ws/chat");
 }
}
