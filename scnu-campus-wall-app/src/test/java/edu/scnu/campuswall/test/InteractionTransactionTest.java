package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.cases.community.impl.InteractionCaseImpl;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InteractionTransactionTest {
    @ParameterizedTest
    @ValueSource(strings = {"like", "likeComment", "comment"})
    void commitsInteractionAndNotificationTogether(String method) {
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus status = new SimpleTransactionStatus();
        when(manager.getTransaction(any(TransactionDefinition.class))).thenReturn(status);
        try (AnnotationConfigApplicationContext context = context(manager, mock(INotificationService.class))) {
            invoke(context.getBean(IInteractionCase.class), method);
            ArgumentCaptor<TransactionDefinition> definition = ArgumentCaptor.forClass(TransactionDefinition.class);
            verify(manager).getTransaction(definition.capture());
            assertEquals(TransactionDefinition.ISOLATION_READ_COMMITTED, definition.getValue().getIsolationLevel());
            assertEquals(TransactionDefinition.PROPAGATION_REQUIRED, definition.getValue().getPropagationBehavior());
            verify(manager).commit(status);
            verify(manager, never()).rollback(any());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"like", "likeComment", "comment"})
    void rollsBackWhenSavingNotificationFails(String method) {
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus status = new SimpleTransactionStatus();
        when(manager.getTransaction(any(TransactionDefinition.class))).thenReturn(status);
        INotificationService notifications = mock(INotificationService.class);
        IllegalStateException failure = new IllegalStateException("通知保存失败");
        doThrow(failure).when(notifications).like(eq("author"), eq("actor"), eq("post"),
                nullable(String.class), anyString(), eq(true));
        doThrow(failure).when(notifications).comment(eq("author"), eq("actor"), eq("post"),
                eq("comment"), anyString());
        try (AnnotationConfigApplicationContext context = context(manager, notifications)) {
            assertSame(failure, assertThrows(IllegalStateException.class,
                    () -> invoke(context.getBean(IInteractionCase.class), method)));
            verify(manager).rollback(status);
            verify(manager, never()).commit(any());
        }
    }

    private AnnotationConfigApplicationContext context(PlatformTransactionManager manager,
                                                       INotificationService notifications) {
        IPostService posts = mock(IPostService.class);
        PostAggregate post = mock(PostAggregate.class);
        when(post.authorId()).thenReturn("author");
        when(posts.get("post")).thenReturn(post);
        when(posts.lock("post")).thenReturn(post);
        IInteractionService interactions = mock(IInteractionService.class);
        CommentEntity comment = new CommentEntity("comment", "post", "author", null, null,
                "评论", List.of(), Instant.EPOCH);
        when(interactions.like("post", "actor", true)).thenReturn(true);
        when(interactions.requireComment("post", "comment")).thenReturn(comment);
        when(interactions.lockComment("post", "comment")).thenReturn(comment);
        when(interactions.likeComment("comment", "actor", true)).thenReturn(true);
        when(interactions.comment("post", "actor", null, "评论", List.of()))
                .thenReturn(new IInteractionService.AddedComment(comment, null));
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.getEnvironment().setActiveProfiles("local");
        context.register(TransactionConfiguration.class, InteractionCaseImpl.class);
        context.registerBean(PlatformTransactionManager.class, () -> manager);
        context.registerBean(IPostService.class, () -> posts);
        context.registerBean(IInteractionService.class, () -> interactions);
        context.registerBean(INotificationService.class, () -> notifications);
        context.registerBean(edu.scnu.campuswall.cases.community.IContentRemovalCase.class,
                () -> mock(edu.scnu.campuswall.cases.community.IContentRemovalCase.class));
        context.registerBean(edu.scnu.campuswall.domain.profile.service.IProfileRemovalService.class,
                () -> mock(edu.scnu.campuswall.domain.profile.service.IProfileRemovalService.class));
        context.refresh();
        return context;
    }

    private void invoke(IInteractionCase interaction, String method) {
        switch (method) {
            case "like" -> interaction.like("post", "actor", true);
            case "likeComment" -> interaction.likeComment("post", "comment", "actor", true);
            case "comment" -> interaction.comment("post", "actor", null, "评论", List.of());
            default -> throw new IllegalArgumentException("未知互动方法");
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class TransactionConfiguration {
    }
}
