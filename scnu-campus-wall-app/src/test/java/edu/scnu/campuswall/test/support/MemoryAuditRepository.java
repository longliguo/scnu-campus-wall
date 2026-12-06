package edu.scnu.campuswall.test.support;

import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/** 仅测试使用，保存真实审核状态以验证待审与公开隔离。 */
public class MemoryAuditRepository implements IAuditRepository, edu.scnu.campuswall.domain.audit.adapter.repository.IAuditProcessingRepository {
    @Override public boolean completeProcessing(AuditEntity result, String token, Instant now) { return complete(result, token, now); }
    @Override public synchronized boolean bindPublishedResource(String id, String resourceId) {
        AuditEntity row = rows.get(id);
        if (row == null || !"APPROVED".equals(row.status()) || row.resourceId() != null) return false;
        rows.put(id, new AuditEntity(row.id(), row.scene(), row.authorId(), row.text(), row.imagesJson(), row.payload(),
                row.status(), row.reason(), resourceId, row.ruleVersion(), row.contentHash(), row.createTime(), row.updateTime(), row.source()));
        return true;
    }
    private final Map<String, AuditEntity> rows = new ConcurrentHashMap<>();
    private final java.util.Set<String> deleted = ConcurrentHashMap.newKeySet();
    @Override public AuditEntity findRecentAutomaticApproval(String scene, String hash, int version, Instant since) {
        return rows.values().stream().filter((AuditEntity row) -> scene.equals(row.scene()) && hash.equals(row.contentHash())
                && row.ruleVersion() == version && "APPROVED".equals(row.status())
                && java.util.Set.of("ALIYUN", "BAILIAN").contains(row.source() == null ? "" : row.source())
                && row.updateTime().isAfter(since) && !deleted.contains(row.id()))
                .max(Comparator.comparing(AuditEntity::updateTime).thenComparing(AuditEntity::id)).orElse(null);
    }
    @Override public synchronized boolean removeOwnPostDraft(String id, String author, Instant now) {
        AuditEntity row = rows.get(id);
        return row != null && "POST".equals(row.scene()) && author.equals(row.authorId())
                && row.resourceId() == null && deleted.add(id);
    }
    private final Predicate<String> publicMedia;
    public MemoryAuditRepository(Predicate<String> publicMedia) { this.publicMedia = publicMedia; }
    @Override public boolean existsNewerApprovedProfile(String author, Instant submittedAt) {
        return rows.values().stream().anyMatch((AuditEntity row) -> !deleted.contains(row.id())
                && "PROFILE".equals(row.scene()) && author.equals(row.authorId())
                && "APPROVED".equals(row.status()) && row.createTime().isAfter(submittedAt));
    }
    @Override public boolean isPublicMedia(String mediaCode) { return publicMedia.test(mediaCode); }
    @Override public void insert(AuditEntity audit) { rows.put(audit.id(), audit); }
    @Override public AuditEntity lockById(String id) { return deleted.contains(id) ? null : rows.get(id); }
    @Override public synchronized boolean updateDecision(String id, String status, String reason, String resource, Instant now) {
        AuditEntity old = rows.get(id);
        if (old == null || deleted.contains(id) || !"PENDING".equals(old.status())) return false;
        rows.put(id, new AuditEntity(old.id(), old.scene(), old.authorId(), old.text(), old.imagesJson(), old.payload(),
                status, reason, resource, old.ruleVersion(), old.contentHash(), old.createTime(), now, "MANUAL"));
        return true;
    }
    @Override public List<AuditEntity> listByAuthorAndStatus(String author, String status, int offset, int limit) {
        return matching(author, status).stream().sorted(Comparator.comparing(AuditEntity::createTime).reversed()
                .thenComparing(AuditEntity::id, Comparator.reverseOrder())).skip(offset).limit(limit).toList();
    }
    @Override public long countByAuthorAndStatus(String author, String status) { return matching(author, status).size(); }
    private List<AuditEntity> matching(String author, String status) {
        return rows.values().stream().filter((AuditEntity row) -> !deleted.contains(row.id())).filter((AuditEntity row) -> java.util.Set.of("POST", "COMMENT", "PROFILE").contains(row.scene())).filter((AuditEntity row) -> author == null || author.equals(row.authorId()))
                .filter((AuditEntity row) -> status == null || status.equals(row.status())).toList();
    }
    @Override public long countRecentByAuthor(String author, Instant since) {
        return matching(author, null).stream().filter((AuditEntity row) -> !row.createTime().isBefore(since)).count();
    }
    @Override public boolean existsRecentDuplicate(String author, String scene, String hash, Instant since) {
        return matching(author, null).stream().anyMatch((AuditEntity row) -> scene.equals(row.scene())
                && hash.equals(row.contentHash()) && !row.createTime().isBefore(since));
    }

    private final Map<String, String> tokens = new ConcurrentHashMap<String, String>();
    private final Map<String, Integer> attempts = new ConcurrentHashMap<String, Integer>();
    private final Map<String, Instant> due = new ConcurrentHashMap<String, Instant>();
    @Override public boolean isPublicPost(String postId) {
        return rows.values().stream().noneMatch((AuditEntity row) -> "POST".equals(row.scene())
                && postId.equals(row.resourceId()) && !"APPROVED".equals(row.status()));
    }
    @Override public List<String> listDuePostIds(Instant now, int limit) {
        return rows.values().stream().filter((AuditEntity row) -> !deleted.contains(row.id())).filter((AuditEntity row) -> java.util.Set.of("POST", "COMMENT", "PROFILE").contains(row.scene()) && "WAITING".equals(row.status())
                && !due.getOrDefault(row.id(), row.createTime()).isAfter(now))
                .sorted(Comparator.comparing(AuditEntity::createTime).thenComparing(AuditEntity::id)).limit(limit).map(AuditEntity::id).toList();
    }
    @Override public synchronized boolean claim(String id, String token, Instant now, Instant deadline) {
        AuditEntity row = rows.get(id);
        if (row == null || deleted.contains(id) || !"WAITING".equals(row.status()) || due.getOrDefault(id, row.createTime()).isAfter(now)) return false;
        tokens.put(id, token); attempts.merge(id, 1, Integer::sum); due.put(id, deadline);
        replace(row, "PROCESSING", "", now);
        return true;
    }
    @Override public synchronized boolean complete(AuditEntity result, String token, Instant now) {
        if (deleted.contains(result.id()) || !token.equals(tokens.get(result.id())) || !due.get(result.id()).isAfter(now)) return false;
        rows.put(result.id(), new AuditEntity(result.id(), result.scene(), result.authorId(), result.text(), result.imagesJson(), result.payload(), result.status(), result.reason(), result.resourceId(), result.ruleVersion(), result.contentHash(), result.createTime(), now, result.source()));
        tokens.remove(result.id());
        return true;
    }
    @Override public synchronized void fail(String id, String token, Instant now, Instant retryAt) {
        if (!token.equals(tokens.get(id))) return;
        replace(rows.get(id), attempts.get(id) >= 3 ? "ERROR" : "WAITING", "审核执行异常", now);
        tokens.remove(id); due.put(id, retryAt);
    }
    @Override public synchronized void recover(Instant now, int limit) {
        List<AuditEntity> expired = rows.values().stream().filter((AuditEntity row) -> "PROCESSING".equals(row.status())
                && !due.get(row.id()).isAfter(now)).limit(limit).toList();
        for (AuditEntity row : expired) fail(row.id(), tokens.get(row.id()), now, now);
    }
    private void replace(AuditEntity row, String status, String reason, Instant now) {
        rows.put(row.id(), new AuditEntity(row.id(), row.scene(), row.authorId(), row.text(), row.imagesJson(), row.payload(),
                status, reason, row.resourceId(), row.ruleVersion(), row.contentHash(), row.createTime(), now, row.source()));
    }
}
