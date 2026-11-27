package edu.scnu.campuswall.trigger.job;

import edu.scnu.campuswall.domain.post.service.IPostSearchSyncService;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 本地单实例定时同步，上一轮结束后间隔三秒执行。 */
@Component
@Profile("local & !search-import")
@EnableScheduling
public class PostSearchSyncJob {
    private final IPostSearchSyncService service;

    public PostSearchSyncJob(IPostSearchSyncService service) {
        this.service = service;
    }

    @Scheduled(fixedDelay = 3000)
    public void syncPendingTasks() {
        service.syncPendingTasks();
    }
}
