package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.infrastructure.dao.IAuditDao;
import edu.scnu.campuswall.infrastructure.dao.po.AuditPO;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.List;

@Repository
public class MysqlAuditRepository implements IAuditRepository, edu.scnu.campuswall.domain.audit.adapter.repository.IAuditProcessingRepository {
    @Override
    public boolean existsNewerApprovedProfile(String author, Instant submittedAt) {
        return dao.getNewerApprovedProfileId(author, submittedAt) != null;
    }
    private final IAuditDao dao;
    private final edu.scnu.campuswall.infrastructure.dao.ITaskDao tasks;
    public MysqlAuditRepository(IAuditDao dao, edu.scnu.campuswall.infrastructure.dao.ITaskDao tasks) { this.dao = dao; this.tasks = tasks; }
    @Override
    public boolean isPublicPost(String postId) { return dao.getPostPublicReference(postId); }
    @Override
    public AuditEntity findRecentAutomaticApproval(String scene, String hash, int version, Instant since) {
        return toEntity(dao.getRecentAutomaticApproval(scene, hash, version, since));
    }
    @Override
    public boolean removeOwnPostDraft(String id, String author, Instant now) {
        return dao.updateOwnPostDraftDeleted(id, author, now) > 0;
    }
    @Override
    public boolean isPublicMedia(String mediaCode) { return dao.getMediaPublicReference(mediaCode); }
    @Override
    public void insert(AuditEntity audit) {
        AuditPO po = new AuditPO();
        po.setId(audit.id());
        po.setScene(audit.scene());
        po.setAuthorId(audit.authorId());
        po.setText(audit.text());
        po.setImagesJson(audit.imagesJson());
        po.setPayload(audit.payload());
        po.setStatus(audit.status());
        po.setSource(audit.source());
        po.setReason(audit.reason());
        po.setResourceId(audit.resourceId());
        po.setRuleVersion(audit.ruleVersion());
        po.setContentHash(audit.contentHash());
        po.setCreateTime(audit.createTime());
        po.setUpdateTime(audit.updateTime());
        dao.insertAudit(po);
    }
    @Override
    public AuditEntity lockById(String id) {
        return toEntity(dao.getAuditForUpdate(id));
    }
    @Override
    @org.springframework.transaction.annotation.Transactional
    public boolean updateDecision(String id, String status, String reason, String resourceId, Instant now) {
        boolean updated = dao.updateAuditDecision(id, status, reason, resourceId, now) > 0;
        if (updated && "APPROVED".equals(status)) {
            AuditEntity audit = toEntity(dao.getAuditForUpdate(id));
            if ("POST".equals(audit.scene())) tasks.insertTask("post_search_sync", resourceId);
        }
        return updated;
    }
    @Override
    public List<String> listDuePostIds(Instant now, int limit) { return dao.listDuePostAudits(now, limit); }
    @Override
    public boolean claim(String id, String token, Instant now, Instant deadline) {
        return dao.updateAuditClaim(id, token, now, deadline) > 0;
    }
    @Override
    @org.springframework.transaction.annotation.Transactional
    public boolean complete(AuditEntity result, String token, Instant now) {
        boolean updated = dao.updateAuditProcessingResult(result.id(), token, result.status(), result.reason(), result.source(), now) > 0;
        if (updated && "APPROVED".equals(result.status()) && "POST".equals(result.scene())) tasks.insertTask("post_search_sync", result.resourceId());
        return updated;
    }
    @Override
    public boolean completeProcessing(AuditEntity result, String token, Instant now) {
        return complete(result, token, now);
    }
    @Override
    public boolean bindPublishedResource(String id, String resourceId) {
        return dao.updateApprovedAuditResource(id, resourceId) == 1;
    }
    @Override
    public void fail(String id, String token, Instant now, Instant retryAt) { dao.updateAuditFailure(id, token, now, retryAt); }
    @Override
    public void recover(Instant now, int limit) { dao.updateExpiredAuditClaims(now, limit); }
    @Override
    public List<AuditEntity> listByAuthorAndStatus(String authorId, String status, int offset, int limit) {
        return dao.listAuditByAuthorAndStatus(authorId, status, offset, limit).stream().map(MysqlAuditRepository::toEntity).toList();
    }
    @Override
    public long countByAuthorAndStatus(String authorId, String status) {
        return dao.countAuditByAuthorAndStatus(authorId, status);
    }
    @Override
    public long countRecentByAuthor(String authorId, Instant since) {
        return dao.countRecentAuditByAuthor(authorId, since);
    }
    @Override
    public boolean existsRecentDuplicate(String authorId, String scene, String hash, Instant since) {
        return dao.countRecentDuplicateAudit(authorId, scene, hash, since) > 0;
    }
    private static AuditEntity toEntity(AuditPO po) {
        if (po == null) { return null; }
        return new AuditEntity(po.getId(), po.getScene(), po.getAuthorId(), po.getText(), po.getImagesJson(), po.getPayload(), po.getStatus(), po.getReason(), po.getResourceId(), po.getRuleVersion(), po.getContentHash(), po.getCreateTime(), po.getUpdateTime(), po.getSource());
    }
}
