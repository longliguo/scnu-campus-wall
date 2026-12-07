package edu.scnu.campuswall.domain.chat.adapter.port;
import edu.scnu.campuswall.domain.chat.model.entity.ChatMessageEntity;
public interface IChatPushPort {
 void message(String first, String second, ChatMessageEntity message);
 void read(String first, String second, String chat, String reader, long seq);
}
