package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.chat.model.aggregate.ChatConversationAggregate;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatRulesTest {
    @Test void protectsMembershipAndReadBoundary() {
        ChatConversationAggregate chat = new ChatConversationAggregate("c", "a", "b", 3L);
        assertEquals("b", chat.peer("a"));
        assertThrows(BusinessException.class, () -> chat.peer("outsider"));
        assertEquals(3L, chat.readPosition("a", 3L));
        assertThrows(BusinessException.class, () -> chat.readPosition("a", 4L));
        assertThrows(BusinessException.class, () -> chat.readPosition("a", -1L));
    }
    @Test void validatesTextAndRetryId() {
        assertEquals("你好", ChatConversationAggregate.content(" 你好 "));
        assertEquals(500, ChatConversationAggregate.content("字".repeat(500)).length());
        assertThrows(BusinessException.class, () -> ChatConversationAggregate.content(" "));
        assertThrows(BusinessException.class, () -> ChatConversationAggregate.content("字".repeat(501)));
        assertThrows(BusinessException.class, () -> ChatConversationAggregate.clientId("bad"));
    }
}
