package edu.scnu.campuswall.domain.audit.adapter.repository;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import java.time.Instant;
import java.util.List;

/** 审核记录持久化；行锁须在用例事务内使用；authorId使用用户code。 */
public interface IAuditRepository {
    /** 在作者锁内读取最新已提交事务，避免并发审批使用旧快照。 */
    boolean existsNewerApprovedProfile(String author, Instant submittedAt);
    boolean isPublicMedia(String mediaCode);
    boolean isPublicPost(String postId);
    AuditEntity findRecentAutomaticApproval(String scene, String hash, int version, Instant since);
    boolean removeOwnPostDraft(String id, String author, Instant now);
    boolean completeProcessing(AuditEntity result, String token, Instant now);
    boolean bindPublishedResource(String id, String resourceId);
    void insert(AuditEntity audit);
    AuditEntity lockById(String id);
    boolean updateDecision(String id, String status, String reason, String resourceId, Instant now);
    List<AuditEntity> listByAuthorAndStatus(String authorId, String status, int offset, int limit);
    long countByAuthorAndStatus(String authorId, String status);
    long countRecentByAuthor(String authorId, Instant since);
    boolean existsRecentDuplicate(String authorId, String scene, String hash, Instant since);
}
