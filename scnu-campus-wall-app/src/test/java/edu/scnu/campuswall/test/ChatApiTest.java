package edu.scnu.campuswall.test;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
class ChatApiTest {
 @Test void rejectsCrossUserAccessAndKeepsHistoryAfterPeerRemoval() throws Exception {
  try(ApiClient api=new ApiClient(true)) {
   String a=api.login("student-a"),b=api.login("student-b");
   String foreign=api.bean(edu.scnu.campuswall.domain.chat.adapter.repository.IChatRepository.class).create("outsider","student-b").id();
   api.call("GET","/chats/"+foreign,a,null,403);
   api.call("GET","/chats/"+foreign+"/messages",a,null,403);
   api.call("PUT","/chats/"+foreign+"/read",a,"{\"throughSeq\":\"0\"}",403);
   api.call("POST","/chats/"+foreign+"/messages",a,"{\"clientMessageId\":\""+UUID.randomUUID()+"\",\"content\":\"越权\"}",403);
   String chat=api.call("POST","/chats",a,"{\"peerId\":\"student-b\"}",200).path("id").asText();
   api.bean(edu.scnu.campuswall.infrastructure.adapter.repository.LocalProfileRepository.class).removeIdentity("student-b");
   assertEquals("已注销用户",api.call("GET","/chats/"+chat,a,null,200).path("name").asText());
   api.call("GET","/chats",b,null,401);
   api.call("POST","/chats/"+chat+"/messages",a,"{\"clientMessageId\":\""+UUID.randomUUID()+"\",\"content\":\"你好\"}",404);
  }
 }
 @Test void sendsRetriesPagesAndReads() throws Exception {
  try (ApiClient api=new ApiClient(true)) {
   String a=api.login("student-a"), b=api.login("student-b");
   api.call("GET","/chats",null,null,401);
   api.call("POST","/chats",a,"{\"peerId\":\"student-a\"}",400);
   String chat=api.call("POST","/chats",a,"{\"peerId\":\"student-b\"}",200).path("id").asText();
   assertEquals(chat,api.call("POST","/chats",b,"{\"peerId\":\"student-a\"}",200).path("id").asText());
   api.call("POST","/chats/"+chat+"/messages",a,"{\"clientMessageId\":\""+UUID.randomUUID()+"\",\"content\":\" \"}",400);
   api.call("POST","/chats/"+chat+"/messages",a,"{\"clientMessageId\":\""+UUID.randomUUID()+"\",\"content\":\""+ "字".repeat(501)+"\"}",400);
   String body="{\"clientMessageId\":\""+UUID.randomUUID()+"\",\"content\":\"你好\"}";
   JsonNode first=api.call("POST","/chats/"+chat+"/messages",a,body,200);
   assertEquals(first,api.call("POST","/chats/"+chat+"/messages",a,body,200));
   assertEquals(first,api.call("GET","/chats/"+chat,b,null,200).path("latest"));
   api.call("POST","/chats/"+chat+"/messages",a,body.replace("你好","改动"),400);
   assertEquals(1,api.call("GET","/chats",b,null,200).path("items").get(0).path("unread").asInt());
   api.call("PUT","/chats/"+chat+"/read",b,"{\"throughSeq\":\"2\"}",400);
   api.call("PUT","/chats/"+chat+"/read",b,"{\"throughSeq\":\"1\"}",200);
   assertEquals(0,api.call("GET","/chats",b,null,200).path("items").get(0).path("unread").asInt());
   api.call("POST","/chats/"+chat+"/messages",a,"{\"clientMessageId\":\""+UUID.randomUUID()+"\",\"content\":\"第二条\"}",200);
   JsonNode page=api.call("GET","/chats/"+chat+"/messages?size=1",b,null,200);
   assertTrue(page.path("hasMore").asBoolean());
   assertEquals("2",page.path("items").get(0).path("seq").asText());
   assertEquals("1",api.call("GET","/chats/"+chat+"/messages?beforeSeq=2",b,null,200).path("items").get(0).path("seq").asText());
   api.call("GET","/chats?cursor=invalid",a,null,400);
   api.call("GET","/chats/"+chat+"/messages?beforeSeq=2&afterSeq=0",a,null,400);
  }
 }
}
