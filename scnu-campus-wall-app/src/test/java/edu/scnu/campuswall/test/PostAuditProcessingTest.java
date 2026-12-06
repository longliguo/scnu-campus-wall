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
    void machineApprovalIsFinalForCommentsAndProfiles() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MutableAuditClock clock = new MutableAuditClock();
        AuditServiceImpl rules = new AuditServiceImpl(rows, new MemoryAuditPolicyRepository(),
                (AuditEntity audit) -> edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO.next(),
                (AuditEntity audit) -> new edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO(
                        edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO.APPROVED, "通过", "ALIYUN"), clock);
        for (String scene : List.of("COMMENT", "PROFILE")) {
            AuditEntity draft = new AuditEntity(scene, scene, "author", "内容", "[]", "[]",
                    "PROCESSING", "", null, 3, scene, clock.instant(), clock.instant());
            assertEquals("APPROVED", rules.evaluate(draft).status());
        }
    }

    @Test
    void automaticApprovalIsReusedButManualRejectionWins() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        MutableAuditClock clock = new MutableAuditClock();
        AuditServiceImpl rules = new AuditServiceImpl(rows, policy,
                (AuditEntity audit) -> edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO.next(),
                (AuditEntity audit) -> new edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO(
                        edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO.APPROVED, "通过", "ALIYUN"), clock);
        AuditEntity first = rules.queuePost("author", "相同内容", "[]", "[]", "same-hash", "first");
        new PostAuditProcessingServiceImpl(rows, rows, rules, clock, rows::complete).processPendingPosts();
        assertEquals("APPROVED", rows.lockById(first.id()).status());
        clock.advanceSeconds(61);
        AuditServiceImpl unavailable = edu.scnu.campuswall.test.TestAuditServices.create(rows, policy, clock);
        AuditEntity second = unavailable.queuePost("author", "相同内容", "[]", "[]", "same-hash", "second");
        new PostAuditProcessingServiceImpl(rows, rows, unavailable, clock, rows::complete).processPendingPosts();
        assertEquals("APPROVED", rows.lockById(second.id()).status());
        assertEquals("HISTORY", rows.lockById(second.id()).source());
        unavailable.rememberDecision(second, "REJECTED", "人工拒绝");
        assertEquals("REJECTED", unavailable.evaluate(second).status());
        assertEquals("PENDING", unavailable.evaluate(new AuditEntity("changed", "POST", "author", "新内容", "[]", "[]",
                "PROCESSING", "", "changed", 3, "changed-hash", clock.instant(), clock.instant())).status());
    }

    @Test
    void reusedApprovalDoesNotExtendOriginalValidity() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        MutableAuditClock clock = new MutableAuditClock();
        rows.insert(new AuditEntity("original", "POST", "author", "内容", "[]", "[]", "APPROVED", "通过", "post",
                3, "hash", clock.instant(), clock.instant(), "ALIYUN"));
        AuditServiceImpl rules = edu.scnu.campuswall.test.TestAuditServices.create(rows, policy, clock);
        AuditEntity input = new AuditEntity("input", "POST", "author", "内容", "[]", "[]", "WAITING", "", "post2",
                3, "hash", clock.instant(), clock.instant());
        assertEquals("APPROVED", rules.evaluate(input).status());
        clock.advanceSeconds(29 * 86400L);
        rows.insert(rules.evaluate(input));
        clock.advanceSeconds(86400);
        assertEquals("PENDING", rules.evaluate(input).status());
    }
    @Test
    void historicalApprovalMakesPostPublicAndCannotBeReviewedAgain() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        MutableAuditClock clock = new MutableAuditClock();
        policy.saveConclusion(new edu.scnu.campuswall.domain.audit.model.valobj.AuditConclusionVO(
                "POST", "hash", 3, "APPROVED", "", "MANUAL", clock.instant().plusSeconds(60)), clock.instant());
        AuditServiceImpl rules = edu.scnu.campuswall.test.TestAuditServices.create(rows, policy, clock);
        AuditEntity queued = rules.queuePost("author", "普通内容", "[]", "[]", "hash", "post");
        assertEquals("WAITING", queued.status());
        assertFalse(rows.isPublicPost("post"));
        new PostAuditProcessingServiceImpl(rows, rows, rules, clock, rows::complete).processPendingPosts();
        assertEquals("APPROVED", rows.lockById(queued.id()).status());
        assertEquals("post", rows.lockById(queued.id()).resourceId());
        assertEquals("HISTORY", rows.lockById(queued.id()).source());
        assertTrue(rows.isPublicPost("post"));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> rules.recordDecision(queued.id(), "REJECTED", "manual", "post"));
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
        new PostAuditProcessingServiceImpl(rows, rows, rules, clock, rows::complete).processPendingPosts();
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
        PostAuditProcessingServiceImpl worker = new PostAuditProcessingServiceImpl(rows, rows, rules, clock, rows::complete);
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
        PostAuditProcessingServiceImpl worker = new PostAuditProcessingServiceImpl(rows, rows, rules, clock, rows::complete);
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
