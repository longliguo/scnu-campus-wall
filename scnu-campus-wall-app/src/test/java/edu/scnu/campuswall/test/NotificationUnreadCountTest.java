package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.LocalNotificationRepository;
import edu.scnu.campuswall.domain.notification.service.impl.NotificationServiceImpl;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NotificationUnreadCountTest {
    @Test
    void countsBeyondFirstPageAndPreservesNewerAndOtherRecipients() {
        LocalNotificationRepository repository = new LocalNotificationRepository();
        NotificationServiceImpl service = new NotificationServiceImpl(repository, org.mockito.Mockito.mock(org.springframework.context.ApplicationEventPublisher.class));
        for (int index = 0; index < 45; index++) {
            repository.add("recipient", "actor", "comment", "post", "comment-" + index, "内容");
        }
        repository.add("other", "actor", "comment", "post", "other", "内容");
        assertEquals(45L, service.unreadCount("recipient", "comment"));
        assertEquals(0L, service.unreadCount("recipient", "like"));
        NotificationEntity boundary = service.list("recipient", "comment", true, 1, 20, null).items().get(0);
        service.markRead("recipient", "comment", boundary.id());
        assertEquals(0L, service.unreadCount("recipient", "comment"));
        repository.add("recipient", "actor", "comment", "post", "new", "新通知");
        assertEquals(1L, service.unreadCount("recipient", "comment"));
        assertEquals(1L, service.unreadCount("other", "comment"));
    }
}
