package edu.scnu.campuswall.test.support;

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

/** 仅测试显式导入，不参与正式应用扫描和打包。 */
@TestConfiguration(proxyBeanMethods = false)
public class MemoryAdapterTestConfiguration {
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
    edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRemovalRepository profileRemoval() {
        return mock(edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRemovalRepository.class);
    }
    @Bean
    edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRemovalRepository notificationRemoval() {
        return mock(edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRemovalRepository.class);
    }
    @Bean
    edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository postRemoval() {
        edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository repository =
                mock(edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository.class);
        org.mockito.Mockito.when(repository.activeCategories()).thenReturn(java.util.List.of("used", "help", "life", "talk", "social", "group"));
        return repository;
    }
}
