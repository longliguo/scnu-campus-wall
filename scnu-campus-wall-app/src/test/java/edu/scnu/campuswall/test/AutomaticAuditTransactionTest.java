package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.audit.impl.ContentAuditCaseImpl;
import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditCompletionService;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.post.service.ICategoryService;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileRemovalService;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutomaticAuditTransactionTest {
    @Test
    void expiredOrRepeatedCompletionCannotPublish() {
        IAuditService audits = mock(IAuditService.class);
        IProfileService profiles = mock(IProfileService.class);
        ContentAuditCaseImpl service = service(audits, profiles);
        service.complete(result(), "expired", Instant.now());
        verifyNoInteractions(profiles);
        verify(audits, never()).bindPublishedResource(anyString(), anyString());
    }

    @Test
    void publicationFailureRollsBackMachineDecision() {
        IAuditService audits = mock(IAuditService.class);
        when(audits.completeProcessing(any(AuditEntity.class), anyString(), any(Instant.class))).thenReturn(true);
        IProfileService profiles = mock(IProfileService.class);
        when(profiles.lock("author")).thenReturn(new ProfileEntity("author", "旧昵称", "", "unverified", "student"));
        when(profiles.update("author", "新昵称", "")).thenThrow(new IllegalStateException("保存失败"));
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus transaction = new SimpleTransactionStatus();
        when(manager.getTransaction(any(TransactionDefinition.class))).thenReturn(transaction);
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(Transactions.class);
            context.registerBean(PlatformTransactionManager.class, () -> manager);
            context.registerBean(ContentAuditCaseImpl.class, () -> service(audits, profiles));
            context.refresh();
            assertThrows(IllegalStateException.class, () -> context.getBean(IAuditCompletionService.class)
                    .complete(result(), "claim", Instant.now()));
            verify(manager).rollback(transaction);
            verify(manager, never()).commit(any());
            verify(audits, never()).bindPublishedResource(anyString(), anyString());
        }
    }

    private static AuditEntity result() {
        Instant now = Instant.now();
        return new AuditEntity("draft", "PROFILE", "author", "新昵称", "[]", "[]",
                "APPROVED", "通过", null, 3, "hash", now, now, "ALIYUN");
    }

    private static ContentAuditCaseImpl service(IAuditService audits, IProfileService profiles) {
        return new ContentAuditCaseImpl(audits, mock(IPostService.class), mock(ICategoryService.class), profiles,
                mock(IProfileRemovalService.class), mock(IMediaService.class), mock(IInteractionCase.class),
                mock(IInteractionService.class), mock(IAdminAccountService.class));
    }

    @Configuration
    @EnableTransactionManagement
    static class Transactions { }
}
