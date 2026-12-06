package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.types.paging.NumberedPageVO;
import java.time.Instant;

public interface IAuditService {
    boolean completeProcessing(AuditEntity result, String token, Instant now);
    void bindPublishedResource(String id, String resourceId);
    void requireCurrentProfileApproval(AuditEntity draft);
    boolean isPublicMedia(String mediaCode);
    boolean isPublicPost(String postId);
    boolean removeOwnPostDraft(String id, String author);
    AuditEntity queuePost(String author, String text, String imagesJson, String payload, String hash, String postId);
    AuditEntity evaluate(AuditEntity audit);
    AuditEntity submitDraft(String author, String scene, String text, String imagesJson, String payload, String hash);
    void rememberDecision(AuditEntity audit, String status, String reason);
    NumberedPageVO<AuditEntity> list(String author, String status, int page, int size);
    AuditEntity lock(String id);
    void recordDecision(String id, String status, String reason, String resourceId);
}
