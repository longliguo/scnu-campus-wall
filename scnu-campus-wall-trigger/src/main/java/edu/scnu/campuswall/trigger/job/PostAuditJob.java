package edu.scnu.campuswall.trigger.job;

import edu.scnu.campuswall.domain.audit.service.IPostAuditProcessingService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 完成一轮后间隔三秒扫描，发布请求不触发审核。 */
@Component
public class PostAuditJob {
    private final IPostAuditProcessingService audits;
    public PostAuditJob(IPostAuditProcessingService audits) { this.audits = audits; }
    @Scheduled(fixedDelay = 3000)
    public void processPendingPosts() { audits.processPendingPosts(); }
}
