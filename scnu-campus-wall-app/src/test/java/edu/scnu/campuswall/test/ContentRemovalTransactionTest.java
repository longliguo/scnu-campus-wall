package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.community.IContentRemovalCase;
import edu.scnu.campuswall.cases.community.impl.ContentRemovalCaseImpl;
import edu.scnu.campuswall.domain.profile.service.IProfileRemovalService;
import edu.scnu.campuswall.domain.post.service.IPostRemovalService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.notification.service.INotificationRemovalService;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.SimpleTransactionStatus;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ContentRemovalTransactionTest {
    @Test
    void userRemovalRollsBackWhenNotificationCleanupFails() {
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus status = new SimpleTransactionStatus();
        when(manager.getTransaction(any(TransactionDefinition.class))).thenReturn(status);
        IProfileRemovalService profiles = mock(IProfileRemovalService.class);
        IPostRemovalService content = mock(IPostRemovalService.class);
        when(content.removeAuthorContent("user", "")).thenReturn(List.of("post"));
        INotificationRemovalService notifications = mock(INotificationRemovalService.class);
        IllegalStateException failure = new IllegalStateException("通知清理失败");
        doThrow(failure).when(notifications).removeDeletedContent("post");
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(Transactions.class, ContentRemovalCaseImpl.class);
            context.registerBean(PlatformTransactionManager.class, () -> manager);
            context.registerBean(IProfileRemovalService.class, () -> profiles);
            context.registerBean(IPostRemovalService.class, () -> content);
            context.registerBean(IPostService.class, () -> mock(IPostService.class));
            context.registerBean(INotificationRemovalService.class, () -> notifications);
            context.refresh();
            assertSame(failure, assertThrows(IllegalStateException.class,
                    () -> context.getBean(IContentRemovalCase.class).removeUser("user")));
            verify(manager).rollback(status);
            verify(manager, never()).commit(any());
            verify(profiles, never()).removeUser("user");
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class Transactions {}
}
