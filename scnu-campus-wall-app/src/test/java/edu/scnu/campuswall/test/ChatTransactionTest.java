package edu.scnu.campuswall.test;
import edu.scnu.campuswall.cases.chat.IChatCase;
import edu.scnu.campuswall.cases.chat.impl.ChatCaseImpl;
import edu.scnu.campuswall.domain.chat.service.IChatService;
import edu.scnu.campuswall.domain.chat.adapter.port.IChatPushPort;
import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.*;
import org.springframework.transaction.TransactionDefinition;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ChatTransactionTest {
 @Configuration @EnableTransactionManagement static class Transactions {}
 static class Manager extends AbstractPlatformTransactionManager {
  final List<String> events=new ArrayList<>();
  protected Object doGetTransaction(){return new Object();}
  protected void doBegin(Object transaction,TransactionDefinition definition){assertEquals(TransactionDefinition.ISOLATION_READ_COMMITTED,definition.getIsolationLevel());}
  protected void doCommit(DefaultTransactionStatus status){events.add("commit");}
  protected void doRollback(DefaultTransactionStatus status){events.add("rollback");}
 }
 @Test void onlyPushesAfterSuccessfulCommit() {
  IChatService chats=mock(IChatService.class);IProfileService profiles=mock(IProfileService.class);IChatPushPort push=mock(IChatPushPort.class);
  when(chats.get("c","a",false)).thenReturn(new ChatConversationAggregate("c","a","b",0L));
  when(profiles.lock("a")).thenReturn(new ProfileEntity("a","A","","unverified",""));
  when(profiles.lock("b")).thenReturn(new ProfileEntity("b","B","","unverified",""));
  ChatMessageEntity message=new ChatMessageEntity("m","c",1L,"a","retry","正文",Instant.EPOCH);
  when(chats.send("c","a","retry","正文")).thenReturn(message);
  Manager manager=new Manager();
  doAnswer((org.mockito.invocation.InvocationOnMock invocation)->{manager.events.add("push");return null;}).when(push).message("a","b",message);
  try(AnnotationConfigApplicationContext context=new AnnotationConfigApplicationContext()) {
   context.register(Transactions.class);
   context.registerBean("transactionManager",Manager.class,()->manager);
   context.registerBean(IChatService.class,()->chats);context.registerBean(IProfileService.class,()->profiles);context.registerBean(IChatPushPort.class,()->push);
   context.registerBean(ChatCaseImpl.class);context.refresh();
   IChatCase service=context.getBean(IChatCase.class);
   service.send("c","a","retry","正文");assertEquals(List.of("commit","push"),manager.events);
   manager.events.clear();reset(push);
   doThrow(new IllegalStateException("连接失败")).when(push).message("a","b",message);
   assertDoesNotThrow(()->service.send("c","a","retry","正文"));
   assertEquals(List.of("commit"),manager.events);
   manager.events.clear();reset(push);
   when(chats.send("c","a","retry","正文")).thenThrow(new IllegalStateException("保存失败"));
   assertThrows(IllegalStateException.class,()->service.send("c","a","retry","正文"));
   assertEquals(List.of("rollback"),manager.events);verifyNoInteractions(push);
  }
 }
}
