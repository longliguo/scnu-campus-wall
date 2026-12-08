package edu.scnu.campuswall.infrastructure.dao;
import edu.scnu.campuswall.infrastructure.dao.po.ChatConversationPO;
import edu.scnu.campuswall.infrastructure.dao.po.ChatMemberPO;
import edu.scnu.campuswall.infrastructure.dao.po.ChatMessagePO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.Instant;
import java.util.List;
@Mapper
public interface IChatDao {
 Long countUnreadMessagesByUser(@Param("user") String user);
 int insertConversation(@Param("row") ChatConversationPO row);
 ChatConversationPO getConversationByPair(@Param("first") String first,@Param("second") String second);
 ChatConversationPO getConversationById(@Param("id") String id,@Param("lock") boolean lock);
 List<ChatConversationPO> listConversationsByIds(@Param("ids") List<String> ids);
 int insertMember(@Param("row") ChatMemberPO row);
 List<ChatMemberPO> listMembersByConversationIds(@Param("ids") List<String> ids);
 List<ChatMemberPO> listMembersByUser(@Param("user") String user,@Param("time") Instant time,@Param("id") String id,@Param("limit") int limit);
 ChatMessagePO getMessageByClientId(@Param("sender") String sender,@Param("client") String client);
 List<ChatMessagePO> listMessagesByIds(@Param("ids") List<String> ids);
 List<Long> listUnreadCounts(@Param("user") String user,@Param("ids") List<String> ids);
 List<ChatMessagePO> listMessages(@Param("chat") String chat,@Param("before") Long before,@Param("after") Long after,@Param("limit") int limit);
 int insertMessage(@Param("row") ChatMessagePO row);
 int updateConversationSeq(@Param("id") String id,@Param("seq") long seq);
 int updateMemberSummary(@Param("chat") String chat,@Param("message") String message,@Param("time") Instant time);
 int updateMemberRead(@Param("chat") String chat,@Param("user") String user,@Param("seq") long seq);
}
