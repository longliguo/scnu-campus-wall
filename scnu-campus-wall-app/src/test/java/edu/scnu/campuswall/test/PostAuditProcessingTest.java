package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditRuleVO;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.audit.service.impl.AuditServiceImpl;
import edu.scnu.campuswall.domain.audit.service.impl.PostAuditProcessingServiceImpl;
import edu.scnu.campuswall.test.support.MemoryAuditRepository;
import edu.scnu.campuswall.test.support.MemoryAuditPolicyRepository;
import edu.scnu.campuswall.test.support.MutableAuditClock;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PostAuditProcessingTest {
    @Test
    void historicalApprovalStillKeepsQueuedPostPrivateForManualReview() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        MutableAuditClock clock = new MutableAuditClock();
        policy.saveConclusion(new edu.scnu.campuswall.domain.audit.model.valobj.AuditConclusionVO(
                "POST", "hash", 2, "APPROVED", "", "MANUAL", clock.instant().plusSeconds(60)), clock.instant());
        AuditServiceImpl rules = edu.scnu.campuswall.test.TestAuditServices.create(rows, policy, clock);
        AuditEntity queued = rules.queuePost("author", "普通内容", "[]", "[]", "hash", "post");
        assertEquals("WAITING", queued.status());
        assertFalse(rows.isPublicPost("post"));
        new PostAuditProcessingServiceImpl(rows, rows, rules, clock).processPendingPosts();
        assertEquals("PENDING", rows.lockById(queued.id()).status());
        assertEquals("post", rows.lockById(queued.id()).resourceId());
        assertEquals("HISTORY", rows.lockById(queued.id()).source());
        rules.recordDecision(queued.id(), "REJECTED", "manual", "post");
        assertEquals("MANUAL", rows.lockById(queued.id()).source());
        assertFalse(rows.isPublicPost("post"));
    }

    @Test
    void prohibitedContentIsAcceptedBeforeBackgroundRejection() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        policy.rules = List.of(new AuditRuleVO(List.of("bad"), "REJECT"));
        MutableAuditClock clock = new MutableAuditClock();
        AuditServiceImpl rules = edu.scnu.campuswall.test.TestAuditServices.create(rows, policy, clock);
        AuditEntity queued = rules.queuePost("author", "bad", "[]", "[]", "hash", "post");
        assertEquals("WAITING", queued.status());
        assertFalse(rows.isPublicPost("post"));
        new PostAuditProcessingServiceImpl(rows, rows, rules, clock).processPendingPosts();
        assertEquals("REJECTED", rows.lockById(queued.id()).status());
        assertEquals("PROHIBITED_PHRASE", rows.lockById(queued.id()).source());
        assertFalse(rows.isPublicPost("post"));
    }

    @Test
    void unfamiliarContentMovesToManualReviewAndIsNotRescanned() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MutableAuditClock clock = new MutableAuditClock();
        IAuditService rules = spy(edu.scnu.campuswall.test.TestAuditServices.create(rows, new MemoryAuditPolicyRepository(), clock));
        AuditEntity queued = rules.queuePost("author", "普通内容", "[]", "[]", "hash", "post");
        PostAuditProcessingServiceImpl worker = new PostAuditProcessingServiceImpl(rows, rows, rules, clock);
        worker.processPendingPosts(); worker.processPendingPosts();
        assertEquals("PENDING", rows.lockById(queued.id()).status());
        verify(rules, times(1)).evaluate(any(AuditEntity.class));
    }

    @Test
    void failuresRetryWhenDueAndStopAfterThreeAttempts() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MutableAuditClock clock = new MutableAuditClock();
        AuditServiceImpl submit = edu.scnu.campuswall.test.TestAuditServices.create(rows, new MemoryAuditPolicyRepository(), clock);
        AuditEntity queued = submit.queuePost("author", "普通内容", "[]", "[]", "hash", "post");
        IAuditService rules = mock(IAuditService.class);
        when(rules.evaluate(any(AuditEntity.class))).thenThrow(new IllegalStateException("private response"));
        PostAuditProcessingServiceImpl worker = new PostAuditProcessingServiceImpl(rows, rows, rules, clock);
        worker.processPendingPosts(); worker.processPendingPosts();
        assertEquals("WAITING", rows.lockById(queued.id()).status());
        verify(rules, times(1)).evaluate(any(AuditEntity.class));
        clock.advanceSeconds(60); worker.processPendingPosts();
        clock.advanceSeconds(60); worker.processPendingPosts();
        assertEquals("ERROR", rows.lockById(queued.id()).status());
        assertFalse(rows.lockById(queued.id()).reason().contains("private"));
        clock.advanceSeconds(60); worker.processPendingPosts();
        verify(rules, times(3)).evaluate(any(AuditEntity.class));
    }

    @Test
    void expiredOwnerCannotOverwriteNewOwnerAndClaimIsExclusive() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MutableAuditClock clock = new MutableAuditClock();
        AuditServiceImpl rules = edu.scnu.campuswall.test.TestAuditServices.create(rows, new MemoryAuditPolicyRepository(), clock);
        AuditEntity queued = rules.queuePost("author", "普通内容", "[]", "[]", "hash", "post");
        assertTrue(rows.claim(queued.id(), "old", clock.instant(), clock.instant().plusSeconds(300)));
        assertFalse(rows.claim(queued.id(), "other", clock.instant(), clock.instant().plusSeconds(300)));
        clock.advanceSeconds(300); rows.recover(clock.instant(), 20);
        assertEquals("WAITING", rows.lockById(queued.id()).status());
        assertTrue(rows.claim(queued.id(), "new", clock.instant(), clock.instant().plusSeconds(300)));
        AuditEntity result = rules.evaluate(queued);
        assertFalse(rows.complete(result, "old", clock.instant()));
        assertTrue(rows.complete(result, "new", clock.instant()));
        assertFalse(rows.complete(result, "new", clock.instant()));
    }
}
