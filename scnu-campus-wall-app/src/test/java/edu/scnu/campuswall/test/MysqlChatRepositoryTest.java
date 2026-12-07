package edu.scnu.campuswall.test;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlChatRepository;
import edu.scnu.campuswall.infrastructure.dao.IChatDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.po.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class MysqlChatRepositoryTest {
 @Test void assemblesNewConversationWithoutInventingLatestMessage() {
  IChatDao dao=mock(IChatDao.class); IProfileDao profiles=mock(IProfileDao.class);
  when(profiles.getUserIdByCode("a")).thenReturn("ua");
  CampusUserPO a=new CampusUserPO();a.setId("ua");a.setUserCode("a");
  CampusUserPO b=new CampusUserPO();b.setId("ub");b.setUserCode("b");
  when(profiles.listUsersByIds(anyList())).thenReturn(List.of(a,b));
  ChatConversationPO chat=new ChatConversationPO();chat.setId("c");chat.setFirstUserId("ua");chat.setSecondUserId("ub");chat.setLastSeq(0L);
  ChatMemberPO ma=member("ua"),mb=member("ub");
  when(dao.listMembersByUser("ua",null,null,21)).thenReturn(List.of(ma));
  when(dao.listMembersByConversationIds(List.of("c"))).thenReturn(List.of(ma,mb));
  when(dao.listConversationsByIds(List.of("c"))).thenReturn(List.of(chat));
  when(dao.listUnreadCounts("ua",List.of("c"))).thenReturn(List.of(0L));
  MysqlChatRepository repository=new MysqlChatRepository(dao,profiles);
  assertNull(repository.summaries("a",null,null,21).get(0).latest());
  assertEquals("b",repository.summary("c","a").conversation().peer("a"));
  verify(dao,never()).listMessagesByIds(anyList());
 }
 private ChatMemberPO member(String user) {
  ChatMemberPO row=new ChatMemberPO();row.setId(user);row.setConversationId("c");row.setUserId(user);row.setLastReadSeq(0L);row.setLastMessageTime(Instant.EPOCH);return row;
 }
}
