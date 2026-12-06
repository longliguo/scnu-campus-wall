package edu.scnu.campuswall.domain.audit.service.impl;

import edu.scnu.campuswall.domain.audit.service.IAuditCompletionService;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditProcessingRepository;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.audit.service.IPostAuditProcessingService;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/** 定时限量处理；判定期间不持有数据库事务或行锁。 */
@Service
public class PostAuditProcessingServiceImpl implements IPostAuditProcessingService {
    private static final int BATCH_SIZE = 20;
    private final IAuditProcessingRepository tasks;
    private final IAuditRepository audits;
    private final IAuditService rules;
    private final Clock clock;
    private final IAuditCompletionService completion;

    @Autowired
    public PostAuditProcessingServiceImpl(IAuditProcessingRepository tasks, IAuditRepository audits, IAuditService rules,
            IAuditCompletionService completion) {
        this(tasks, audits, rules, Clock.systemUTC(), completion);
    }

    public PostAuditProcessingServiceImpl(IAuditProcessingRepository tasks, IAuditRepository audits, IAuditService rules,
            Clock clock, IAuditCompletionService completion) {
        this.tasks = tasks; this.audits = audits; this.rules = rules; this.clock = clock;
        this.completion = completion;
    }

    @Override
    public void processPendingPosts() {
        Instant now = clock.instant();
        tasks.recover(now, BATCH_SIZE);
        for (String id : tasks.listDuePostIds(now, BATCH_SIZE)) {
            String token = UUID.randomUUID().toString();
            Instant started = clock.instant();
            if (!tasks.claim(id, token, started, started.plusSeconds(300))) continue;
            try {
                AuditEntity audit = audits.lockById(id);
                completion.complete(rules.evaluate(audit), token, clock.instant());
            } catch (RuntimeException failure) {
                // 不记录送审内容及异常消息，避免将用户内容或底层敏感响应带入日志。
                Instant failedAt = clock.instant();
                tasks.fail(id, token, failedAt, failedAt.plusSeconds(60));
            }
        }
    }
}
