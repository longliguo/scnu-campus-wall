package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.valobj.NotificationUnreadChangedVO;
import edu.scnu.campuswall.domain.notification.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationPushTransactionTest {
    @Configuration
    @EnableTransactionManagement
    static class Transactions {}

    static class Manager extends AbstractPlatformTransactionManager {
        final List<String> events = new ArrayList<>();
        protected Object doGetTransaction() { return new Object(); }
        protected void doBegin(Object transaction, TransactionDefinition definition) {}
        protected void doCommit(DefaultTransactionStatus status) { events.add("commit"); }
        protected void doRollback(DefaultTransactionStatus status) { events.add("rollback"); }
    }

    static class Listener {
        private final Manager manager;
        Listener(Manager manager) { this.manager = manager; }
        @TransactionalEventListener(fallbackExecution = true)
        public void changed(NotificationUnreadChangedVO event) { manager.events.add("push:" + event.recipient()); }
    }

    @Test
    void pushesOnlyAfterCommitAndDiscardsRolledBackChanges() {
        Manager manager = new Manager();
        INotificationRepository repository = mock(INotificationRepository.class);
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(Transactions.class);
            context.registerBean("transactionManager", Manager.class, () -> manager);
            context.registerBean(Listener.class, () -> new Listener(manager));
            context.refresh();
            NotificationServiceImpl service = new NotificationServiceImpl(repository, context);
            TransactionTemplate transaction = new TransactionTemplate(manager);
            transaction.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                service.comment("recipient", "actor", "post", "comment", "评论");
                assertTrue(manager.events.isEmpty());
            });
            assertEquals(List.of("commit", "push:recipient"), manager.events);
            manager.events.clear();
            transaction.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                service.markRead("recipient", null, null);
                status.setRollbackOnly();
            });
            assertEquals(List.of("rollback"), manager.events);
            manager.events.clear();
            service.like("recipient", "actor", "post", null, "", false);
            assertEquals(List.of("push:recipient"), manager.events);
        }
    }
}
