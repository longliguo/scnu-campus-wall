package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditConclusionVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditRuleVO;
import java.util.ArrayList;
import java.util.List;
import edu.scnu.campuswall.domain.audit.service.impl.AuditServiceImpl;
import edu.scnu.campuswall.test.support.MemoryAuditPolicyRepository;
import edu.scnu.campuswall.test.support.MemoryAuditRepository;
import edu.scnu.campuswall.test.support.MutableAuditClock;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuditPipelineTest {
    @Test
    void semanticApprovalStopsSafetyAndWorkerPublishesOnlyOnce() {
        MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
        MutableAuditClock clock = new MutableAuditClock();
        List<String> calls = new ArrayList<String>();
        AuditServiceImpl service = new AuditServiceImpl(rows, new MemoryAuditPolicyRepository(),
                (AuditEntity audit) -> { calls.add("qwen"); return new AuditResultVO(AuditDecisionEnumVO.APPROVED, "通过"); },
                (AuditEntity audit) -> { fail("千问通过后不得调用阿里云"); return AuditResultVO.next(); }, clock);
        AuditEntity draft = service.queuePost("user", "text", "[]", "[]", "hash", "post");
        edu.scnu.campuswall.domain.audit.service.impl.PostAuditProcessingServiceImpl worker =
                new edu.scnu.campuswall.domain.audit.service.impl.PostAuditProcessingServiceImpl(rows, rows, service, clock, rows::complete);
        assertFalse(rows.isPublicPost("post"));
        worker.processPendingPosts();
        worker.processPendingPosts();
        assertEquals("APPROVED", rows.lockById(draft.id()).status());
        assertEquals("BAILIAN", rows.lockById(draft.id()).source());
        assertTrue(rows.isPublicPost("post"));
        assertEquals(List.of("qwen"), calls);
    }

    @Test
    void uncertainSemanticResultReachesSafetyAndKeepsItsDecision() {
        for (AuditDecisionEnumVO decision : List.of(AuditDecisionEnumVO.CONTINUE, AuditDecisionEnumVO.APPROVED, AuditDecisionEnumVO.REVIEW, AuditDecisionEnumVO.REJECTED)) {
            edu.scnu.campuswall.infrastructure.gateway.QwenAuditClient client = org.mockito.Mockito.mock(edu.scnu.campuswall.infrastructure.gateway.QwenAuditClient.class);
            org.mockito.Mockito.when(client.check("POST", "text", List.of())).thenReturn("REVIEW");
            edu.scnu.campuswall.infrastructure.adapter.port.QwenSemanticAuditPort semantic = new edu.scnu.campuswall.infrastructure.adapter.port.QwenSemanticAuditPort(client, org.mockito.Mockito.mock(edu.scnu.campuswall.domain.post.service.IMediaService.class));
            List<String> calls = new ArrayList<String>();
            AuditServiceImpl service = new AuditServiceImpl(new MemoryAuditRepository((String id) -> false),
                    new MemoryAuditPolicyRepository(), semantic, (AuditEntity audit) -> {
                        calls.add("aliyun"); return new AuditResultVO(decision, "safety");
                    }, new MutableAuditClock());
            AuditEntity draft = service.queuePost("user", "text", "[]", "[]", "hash", "post");
            AuditEntity result = service.evaluate(draft);
            assertEquals(List.of("aliyun"), calls);
            assertEquals(decision == AuditDecisionEnumVO.REJECTED ? "REJECTED" : decision == AuditDecisionEnumVO.APPROVED ? "APPROVED" : "PENDING", result.status());
            assertEquals(decision == AuditDecisionEnumVO.CONTINUE ? null : "ALIYUN", result.source());
        }
    }

    @Test
    void localRulesPrecedeHistoricalApproval() {
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        MutableAuditClock clock = new MutableAuditClock();
        List<String> calls = new ArrayList<String>();
        AuditServiceImpl service = new AuditServiceImpl(new MemoryAuditRepository((String id) -> false), policy,
                (AuditEntity audit) -> { calls.add("qwen"); return AuditResultVO.next(); },
                (AuditEntity audit) -> { calls.add("aliyun"); return AuditResultVO.next(); }, clock);
        AuditEntity draft = service.queuePost("user", "正文", "[]", "[]", "hash", "post");
        assertEquals("PENDING", service.evaluate(draft).status());
        assertEquals(List.of("qwen", "aliyun"), calls);
        calls.clear();
        policy.saveConclusion(new AuditConclusionVO("POST", "hash", 3, "APPROVED", "", "MANUAL",
                clock.instant().plusSeconds(60)), clock.instant());
        assertEquals("APPROVED", service.evaluate(draft).status());
        assertTrue(calls.isEmpty());
        policy.rules = List.of(new AuditRuleVO(List.of("正文"), "REJECT"));
        service.refreshRules();
        assertEquals("REJECTED", service.evaluate(draft).status());
        assertEquals("PROHIBITED_PHRASE", service.evaluate(draft).source());
        assertTrue(calls.isEmpty());
    }

    @Test
    void semanticRejectionAndReviewAvoidAliyunCharges() {
        for (AuditDecisionEnumVO decision : List.of(AuditDecisionEnumVO.REJECTED, AuditDecisionEnumVO.REVIEW)) {
            AuditServiceImpl service = new AuditServiceImpl(new MemoryAuditRepository((String id) -> false),
                    new MemoryAuditPolicyRepository(), (AuditEntity audit) -> new AuditResultVO(decision, "语义结果"),
                    (AuditEntity audit) -> { fail("语义终止后不能调用阿里云"); return AuditResultVO.next(); }, new MutableAuditClock());
            AuditEntity draft = service.queuePost("user", "正文", "[]", "[]", "hash", "post");
            assertEquals(decision == AuditDecisionEnumVO.REJECTED ? "REJECTED" : "PENDING", service.evaluate(draft).status());
            assertEquals("BAILIAN", service.evaluate(draft).source());
        }
    }

    @Test
    void workerProcessesCommentsAndProfilesWithoutPublishingThem() {
        for (String scene : List.of("COMMENT", "PROFILE")) {
            MemoryAuditRepository rows = new MemoryAuditRepository((String id) -> false);
            MutableAuditClock clock = new MutableAuditClock();
            AuditServiceImpl service = TestAuditServices.create(rows, new MemoryAuditPolicyRepository(), clock);
            AuditEntity draft = service.submitDraft("user", scene, "正文", "[]", "[]", "hash");
            new edu.scnu.campuswall.domain.audit.service.impl.PostAuditProcessingServiceImpl(rows, rows, service, clock, rows::complete).processPendingPosts();
            assertEquals("PENDING", rows.lockById(draft.id()).status());
            assertNull(rows.lockById(draft.id()).resourceId());
        }
    }

    @Test
    void historicalApprovalPassesWithoutRemoteChecks() {
        MutableAuditClock clock = new MutableAuditClock();
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        policy.saveConclusion(new AuditConclusionVO("POST", "hash", 3, "APPROVED", "", "MANUAL",
                clock.instant().plusSeconds(60)), clock.instant());
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(new MemoryAuditRepository((String id) -> false), policy, clock);
        AuditEntity queued = service.queuePost("user", "text", "[]", "[]", "hash", "post");
        assertEquals("APPROVED", service.evaluate(queued).status());
        assertEquals("HISTORY", service.evaluate(queued).source());
    }

    @Test
    void commentSubmissionQueuesWithoutRunningRemoteChecksInTransaction() {
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(new MemoryAuditRepository((String id) -> false),
                new MemoryAuditPolicyRepository(), new MutableAuditClock());
        assertEquals("WAITING", service.submitDraft("user", "COMMENT", "text", "[]", "[]", "hash").status());
    }
}
