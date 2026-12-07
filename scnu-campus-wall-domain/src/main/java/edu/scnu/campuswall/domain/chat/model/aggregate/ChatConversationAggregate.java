package edu.scnu.campuswall.domain.chat.model.aggregate;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.util.UUID;
/** 二人会话的成员与已读边界。 */
public record ChatConversationAggregate(String id, String firstUser, String secondUser, Long lastSeq) {
 public String peer(String user) {
  if (firstUser.equals(user)) return secondUser;
  if (secondUser.equals(user)) return firstUser;
  throw new BusinessException(BusinessException.Kind.FORBIDDEN, "无权访问该会话");
 }
 public long readPosition(String user, long seq) {
  peer(user);
  if (seq < 0 || seq > lastSeq) throw BusinessException.invalid("已读位置无效");
  return seq;
 }
 public static String content(String text) {
  String value = text == null ? "" : text.strip();
  if (value.isBlank() || value.length() > 500) throw BusinessException.invalid("消息应为1至500个字符");
  return value;
 }
 public static String clientId(String id) {
  if (id == null || !id.matches("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}"))
   throw BusinessException.invalid("客户端消息编号无效");
  return UUID.fromString(id).toString();
 }
}
