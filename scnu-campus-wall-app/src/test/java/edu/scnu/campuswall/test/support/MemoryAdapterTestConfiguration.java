package edu.scnu.campuswall.test.support;

import edu.scnu.campuswall.domain.assistant.adapter.port.IAssistantPort;
import edu.scnu.campuswall.domain.assistant.adapter.repository.IAssistantRepository;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostSearchSyncRepository;
import edu.scnu.campuswall.infrastructure.adapter.port.LocalMediaStoragePort;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalFeedbackRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalInteractionRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalMediaRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalNotificationRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalProfileRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.LocalReportRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 仅测试显式导入，不参与正式应用扫描和打包。 */
@TestConfiguration(proxyBeanMethods = false)
public class MemoryAdapterTestConfiguration {
    @Bean
    IAssistantRepository assistantRepository() {
        IAssistantRepository repository = mock(IAssistantRepository.class);
        when(repository.settings()).thenReturn(new AssistantSettingsVO(false, "", ""));
        return repository;
    }
    @Bean
    IAssistantPort assistantPort() {
        return mock(IAssistantPort.class);
    }
 @Bean MemoryChatRepository chatRepository() { return new MemoryChatRepository(); }
 @Bean edu.scnu.campuswall.domain.audit.adapter.port.IAuditConfigurationPort auditConfiguration() {
  return mock(edu.scnu.campuswall.domain.audit.adapter.port.IAuditConfigurationPort.class);
 }

    @Bean
    edu.scnu.campuswall.domain.audit.adapter.port.ISemanticAuditPort semanticAudit() {
        return (edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit) -> edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO.next();
    }
    @Bean
    edu.scnu.campuswall.domain.audit.adapter.port.IContentSafetyPort contentSafety() {
        return (edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit) -> edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO.next();
    }

    @Bean
    MemoryAuditPolicyRepository auditPolicy() { return new MemoryAuditPolicyRepository(); }
    @Bean
    MutableAuditClock auditClock() { return new MutableAuditClock(); }
    @Bean
    @org.springframework.context.annotation.Primary
    edu.scnu.campuswall.domain.audit.service.IAuditService testAuditService(MemoryAuditRepository audits, MemoryAuditPolicyRepository policy, MutableAuditClock clock) {
        return edu.scnu.campuswall.test.TestAuditServices.create(audits, policy, clock);
    }

    @Bean
    MemoryAuditRepository audits(LocalPostRepository posts, LocalInteractionRepository comments) {
        MemoryAuditRepository repository = new MemoryAuditRepository((String id) -> posts.matching(null, "", null)
                .anyMatch((edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate post) -> post.images().contains(id))
                || comments.moderationComments().stream().anyMatch((edu.scnu.campuswall.domain.post.model.entity.CommentEntity comment) ->
                        comment.images().contains(id) && posts.find(comment.postId()).filter((edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate post) -> !post.removed()).isPresent()));
        posts.setVisibility(repository::isPublicPost);
        return repository;
    }
    @Bean
    edu.scnu.campuswall.infrastructure.adapter.repository.LocalCategoryRepository categories() {
        return new edu.scnu.campuswall.infrastructure.adapter.repository.LocalCategoryRepository();
    }
    @Bean
    MemoryContentModerationRepository contentModeration(LocalPostRepository posts, LocalInteractionRepository comments) {
        return new MemoryContentModerationRepository(posts, comments);
    }
    @Bean
    edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository adminAccounts() {
        return mock(edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository.class);
    }
    @Bean
    LocalProfileRepository profiles() { return new LocalProfileRepository(); }
    @Bean
    LocalInteractionRepository interactions() { return new LocalInteractionRepository(); }
    @Bean
    LocalPostRepository posts(LocalInteractionRepository interactions) { return new LocalPostRepository(interactions); }
    @Bean
    LocalMediaRepository media() { return new LocalMediaRepository(); }
    @Bean
    LocalNotificationRepository notifications() { return new LocalNotificationRepository(); }
    @Bean
    LocalReportRepository reports() { return new LocalReportRepository(); }
    @Bean
    LocalFeedbackRepository feedback() { return new LocalFeedbackRepository(); }
    @Bean
    LocalMediaStoragePort storage() { return new LocalMediaStoragePort(); }
    @Bean
    MemoryPostSearchPort search(LocalPostRepository posts) { return new MemoryPostSearchPort(posts); }
    @Bean
    IPostSearchSyncRepository searchTasks() { return mock(IPostSearchSyncRepository.class); }
    @Bean
    edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRemovalRepository profileRemoval(LocalProfileRepository profiles) {
        edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRemovalRepository repository =
                mock(edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRemovalRepository.class);
        org.mockito.Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
            profiles.removeIdentity(invocation.getArgument(0));
            return null;
        }).when(repository).removeUser(org.mockito.ArgumentMatchers.anyString());
        return repository;
    }
    @Bean
    edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRemovalRepository notificationRemoval() {
        return mock(edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRemovalRepository.class);
    }
    @Bean
    edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository postRemoval(LocalInteractionRepository comments) {
        edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository repository =
                mock(edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository.class);
        org.mockito.Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
            comments.removeModerationComment(invocation.getArgument(1, String.class));
            return null;
        }).when(repository).removeCommentTree(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
        return repository;
    }
    @Bean
    edu.scnu.campuswall.domain.post.adapter.repository.IOwnPostRepository ownPosts(LocalPostRepository posts, MemoryAuditRepository audits) {
        return new MemoryOwnPostRepository(posts, audits);
    }
}
