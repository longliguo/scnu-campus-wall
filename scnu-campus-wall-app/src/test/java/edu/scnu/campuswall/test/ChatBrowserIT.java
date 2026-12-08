package edu.scnu.campuswall.test;
import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
/** 显式运行：-Dtest=ChatBrowserIT；需要本机 Chrome 和已有前端 node_modules。 */
class ChatBrowserIT {
 @Test void rendersAndExchangesMessagesInTwoBrowsers() throws Exception {
  try(ApiClient api=new ApiClient(true)) {
   Path root=Path.of(System.getProperty("user.dir")).getParent();
   ProcessBuilder builder=new ProcessBuilder("node","test/chat-live.browser.mjs");
   builder.directory(root.resolve("scnu-campus-wall-frontend-weixin").toFile());
   builder.environment().put("CHAT_BACKEND",api.chatSocketUri().toString().replace("ws://","http://").replace("/ws/chat",""));
   String recipient=api.login("student-b");
   String post=api.approvedCall("POST","/posts",recipient,"{\"category\":\"life\",\"content\":\"消息推送测试\"}",201).path("id").asText();
   builder.environment().put("INBOX_TEST_POST",post);
   builder.redirectErrorStream(true);
   builder.redirectOutput(root.resolve("log/chat-browser-live.log").toFile());
   Process process=builder.start();
   try {
    assertTrue(process.waitFor(150,TimeUnit.SECONDS),"浏览器验证超时");
    assertEquals(0,process.exitValue(),"查看 log/chat-browser-live.log");
   } finally {process.destroyForcibly();}
  }
 }
}
