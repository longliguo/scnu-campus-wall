package edu.scnu.campuswall.cases.chat.model;
import edu.scnu.campuswall.domain.chat.model.valobj.ChatSummaryVO;
/** 私聊与用户公开资料的跨领域视图。 */
public record ChatConversationView(ChatSummaryVO summary,String peerId,String name,String avatar) {}
