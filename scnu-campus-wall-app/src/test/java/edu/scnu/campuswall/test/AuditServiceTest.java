package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.impl.AuditServiceImpl;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.time.Instant;
import edu.scnu.campuswall.test.support.MemoryAuditPolicyRepository;
import edu.scnu.campuswall.domain.audit.model.valobj.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuditServiceTest {
    @Test
    void newPolicyDoesNotReuseOldRejection() {
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        Instant now = Instant.now();
        policy.saveConclusion(new AuditConclusionVO("POST", "hash", 1, "REJECTED", "old", "MANUAL", now.plusSeconds(60)), now);
        AuditServiceImpl service = TestAuditServices.create(new MemoryAudits(), policy);
        AuditEntity result = evaluateDraft(service, "user", "POST", "text", "[]", "{}", "hash");
        assertEquals(3, result.ruleVersion());
        assertEquals("PENDING", result.status());
        assertNull(result.source());
    }

    @Test
    void manualConclusionsKeepSnapshotPolicyAndHaveExpiry() {
        MemoryAudits repository = new MemoryAudits();
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        Instant now = Instant.now();
        AuditEntity old = new AuditEntity("old", "POST", "user", "text", "[]", "[]", "PENDING", "", null, 0, "hash", now, now);
        edu.scnu.campuswall.test.TestAuditServices.create(repository, policy).rememberDecision(old, "REJECTED", "reason");
        assertEquals(0, policy.conclusions.get("POST:hash").policyVersion());
        assertEquals("MANUAL", policy.conclusions.get("POST:hash").source());
        assertTrue(policy.conclusions.get("POST:hash").expiresAt().isAfter(now));
        assertTrue(repository.rows.isEmpty());
    }

    @Test
    void currentRuleOverridesOldApprovalButReviewSignalCanReuseConclusion() {
        MemoryAudits repository = new MemoryAudits();
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        policy.rules = List.of(new AuditRuleVO(List.of("bad"), "REJECT"),new AuditRuleVO(List.of("maybe"), "REVIEW"));
        policy.saveConclusion(new AuditConclusionVO("POST","hash",3,"APPROVED","","MANUAL",Instant.now().plusSeconds(60)),Instant.now());
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(repository, policy);
        assertEquals("REJECTED",evaluateDraft(service, "user","POST","bad","[]","{}","hash").status());
        assertEquals("PENDING",evaluateDraft(service, "user","POST","maybe","[]","{}","hash").status());
        assertEquals(1,policy.conclusions.size());
    }

    @Test
    void expiredConclusionCannotApprove() {
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        policy.saveConclusion(new AuditConclusionVO("POST","hash",3,"APPROVED","","MANUAL",Instant.EPOCH),Instant.EPOCH);
        assertEquals("PENDING",evaluateDraft(edu.scnu.campuswall.test.TestAuditServices.create(new MemoryAudits(),policy), "user","POST","text","[]","{}","hash").status());
    }

    @Test
    void unfamiliarContentRemainsPendingAndIsSaved() {
        MemoryAudits repository = new MemoryAudits();
        AuditEntity result = edu.scnu.campuswall.test.TestAuditServices.create(repository, new MemoryAuditPolicyRepository()).submitDraft("user", "POST", "普通内容", "[]", "{}", "hash");
        assertEquals("WAITING", result.status());
        assertEquals("WAITING", repository.rows.get(0).status());
        assertEquals(result.id(), repository.rows.get(0).id());
    }

    @Test
    void exactFinalConclusionCanBeReusedButNewHashCannot() {
        MemoryAudits repository = new MemoryAudits();
        Instant now = Instant.now();
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        policy.saveConclusion(new AuditConclusionVO("POST","same",3,"APPROVED","","MANUAL",now.plusSeconds(60)),now);
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(repository, policy);
        assertEquals("APPROVED", evaluateDraft(service, "user", "POST", "正文", "[]", "{}", "same").status());
        assertEquals("PENDING", evaluateDraft(service, "user", "POST", "正文", "[new-image]", "{}", "new").status());
        assertTrue(repository.rows.stream().allMatch((AuditEntity saved) -> "WAITING".equals(saved.status()) && saved.resourceId() == null));
    }

    @Test
    void frequencyAndDuplicatesAreRejectedBeforeInsert() {
        MemoryAudits repository = new MemoryAudits();
        repository.recent = 1;
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(repository, new MemoryAuditPolicyRepository());
        assertThrows(BusinessException.class, () -> evaluateDraft(service, "user", "POST", "正文", "[]", "{}", "hash"));
        assertTrue(repository.rows.isEmpty());
        repository.recent = 0;
        repository.duplicate = true;
        assertThrows(BusinessException.class, () -> evaluateDraft(service, "user", "POST", "正文", "[]", "{}", "hash"));
    }

    @Test
    void rejectionRequiresReasonAndRepeatedDecisionFails() {
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(new MemoryAudits(), new MemoryAuditPolicyRepository());
        assertThrows(BusinessException.class, () -> service.recordDecision("id", "REJECTED", "", null));
        assertThrows(BusinessException.class, () -> service.recordDecision("id", "APPROVED", "", "post"));
        assertThrows(BusinessException.class, () -> service.list(null, "UNKNOWN", 1, 20));
    }

    @Test
    void rejectedConclusionIsReusableButDifferentSceneAndHashAreNot() {
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        policy.saveConclusion(new AuditConclusionVO("POST","hash",3,"REJECTED","manual reason","MANUAL",Instant.now().plusSeconds(60)),Instant.now());
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(new MemoryAudits(),policy);
        assertEquals("REJECTED",evaluateDraft(service, "user","POST","text","[]","{}","hash").status());
        assertEquals("PENDING",evaluateDraft(service, "user","COMMENT","text","[]","{}","hash").status());
        assertEquals("PENDING",evaluateDraft(service, "user","POST","text","[]","{}","new-image-hash").status());
        policy.conclusions.clear();
        assertEquals("PENDING",evaluateDraft(service, "user","POST","text","[]","{}","hash").status());
    }

    @Test
    void refreshingRulesReplacesSnapshotAndInvalidRefreshKeepsPreviousRules() {
        MemoryAuditPolicyRepository policy = new MemoryAuditPolicyRepository();
        AuditServiceImpl service = edu.scnu.campuswall.test.TestAuditServices.create(new MemoryAudits(),policy);
        assertEquals("PENDING",evaluateDraft(service, "user","POST","bad","[]","{}","hash").status());
        policy.rules=List.of(new AuditRuleVO(List.of("bad"),"REJECT"));
        service.refreshRules();
        assertEquals("REJECTED",evaluateDraft(service, "user","POST","bad","[]","{}","hash").status());
        policy.rules=List.of(new AuditRuleVO(List.of(),"REJECT"));
        assertThrows(IllegalArgumentException.class,service::refreshRules);
        assertEquals("REJECTED",evaluateDraft(service, "user","POST","bad","[]","{}","hash").status());
    }

    private static AuditEntity evaluateDraft(AuditServiceImpl service, String author, String scene, String text,
            String images, String payload, String hash) {
        return service.evaluate(service.submitDraft(author, scene, text, images, payload, hash));
    }

    private static final class MemoryAudits implements IAuditRepository {
        @Override public boolean completeProcessing(AuditEntity result, String token, Instant now) { return false; }
        @Override public boolean bindPublishedResource(String id, String resourceId) { return false; }
        @Override public boolean existsNewerApprovedProfile(String author, Instant submittedAt) {
            return rows.stream().anyMatch((AuditEntity row) -> "PROFILE".equals(row.scene())
                    && author.equals(row.authorId()) && "APPROVED".equals(row.status())
                    && row.createTime().isAfter(submittedAt));
        }
        @Override public AuditEntity findRecentAutomaticApproval(String scene, String hash, int version, Instant since) { return null; }
        @Override public boolean removeOwnPostDraft(String id, String author, Instant now) { return false; }
        private final List<AuditEntity> rows = new ArrayList<>();
        private long recent;
        private boolean duplicate;
        @Override public boolean isPublicPost(String postId) { return true; }
        @Override public boolean isPublicMedia(String mediaCode) { return false; }
        @Override public void insert(AuditEntity audit) { rows.add(audit); }
        @Override public AuditEntity lockById(String id) { return null; }
        @Override public boolean updateDecision(String id, String status, String reason, String resourceId, Instant now) { return false; }
        @Override public List<AuditEntity> listByAuthorAndStatus(String authorId, String status, int offset, int limit) { return List.of(); }
        @Override public long countByAuthorAndStatus(String authorId, String status) { return rows.size(); }
        @Override public long countRecentByAuthor(String authorId, Instant since) { return recent; }
        @Override public boolean existsRecentDuplicate(String authorId, String scene, String hash, Instant since) { return duplicate; }
    }
}
