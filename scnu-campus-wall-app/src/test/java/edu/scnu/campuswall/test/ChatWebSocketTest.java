package edu.scnu.campuswall.test;
import org.junit.jupiter.api.Test;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class ChatWebSocketTest {
 private void assertCounts(String frame,int likes,int comments,int chats) throws Exception {
  com.fasterxml.jackson.databind.JsonNode envelope=new com.fasterxml.jackson.databind.ObjectMapper().readTree(frame);
  assertEquals("INBOX_COUNTS",envelope.path("type").asText());
  assertEquals(likes,envelope.path("data").path("like").asInt());
  assertEquals(comments,envelope.path("data").path("comment").asInt());
  assertEquals(chats,envelope.path("data").path("chat").asInt());
 }

 static final class Inbox implements WebSocket.Listener {
  final LinkedBlockingQueue<String> frames=new LinkedBlockingQueue<>();
  private final StringBuilder fragments=new StringBuilder();
  public void onOpen(WebSocket socket) {socket.request(1);}
  public CompletionStage<?> onText(WebSocket socket,CharSequence text,boolean last) {
   fragments.append(text);if(last){frames.add(fragments.toString());fragments.setLength(0);}
   socket.request(1);return CompletableFuture.completedFuture(null);
  }
  String next() throws InterruptedException {String text=frames.poll(10,TimeUnit.SECONDS);assertNotNull(text,"应收到推送");return text;}
 }
 @Test void authenticatesPushesReadsAndRejectsInvalidCredentials() throws Exception {
  try(ApiClient api=new ApiClient(true)) {
   String a=api.login("student-a"),b=api.login("student-b");
   String chat=api.call("POST","/chats",a,"{\"peerId\":\"student-b\"}",200).path("id").asText();
   Inbox inbox=new Inbox();
   WebSocket socket=HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(api.chatSocketUri(),inbox).join();
   try {
    socket.sendText("{\"type\":\"AUTH\",\"data\":{\"token\":\""+b+"\"}}",true).join();
    assertTrue(inbox.next().contains("AUTH_OK"));
    assertCounts(inbox.next(),0,0,0);
    api.call("POST","/chats/"+chat+"/messages",a,"{\"clientMessageId\":\""+UUID.randomUUID()+"\",\"content\":\"实时推送\"}",200);
    assertTrue(inbox.next().contains("MESSAGE"));
    assertCounts(inbox.next(),0,0,1);
    api.call("PUT","/chats/"+chat+"/read",b,"{\"throughSeq\":\"1\"}",200);
    assertTrue(inbox.next().contains("READ"));
    assertCounts(inbox.next(),0,0,0);
    edu.scnu.campuswall.domain.notification.service.INotificationService notices=api.bean(edu.scnu.campuswall.domain.notification.service.INotificationService.class);
    notices.like("student-b","student-a","post",null,"",true);
    assertCounts(inbox.next(),1,0,0);
    notices.comment("student-b","student-a","post","comment","评论");
    assertCounts(inbox.next(),1,1,0);
    notices.markRead("student-b",null,null);
    assertCounts(inbox.next(),0,0,0);
    notices.like("student-b","student-a","post",null,"",false);
    assertCounts(inbox.next(),0,0,0);
    socket.sendText("{\"type\":\"PING\"}",true).join();assertTrue(inbox.next().contains("PONG"));
   } finally {socket.abort();}
   Inbox invalid=new Inbox();
   WebSocket rejected=HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(api.chatSocketUri(),invalid).join();
   try {
    rejected.sendText("{\"type\":\"AUTH\",\"data\":{\"token\":\"invalid\"}}",true).join();
    assertTrue(invalid.next().contains("UNAUTHENTICATED"));
   } finally {rejected.abort();}
  }
 }
}
