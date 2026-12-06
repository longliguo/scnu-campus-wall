package edu.scnu.campuswall.infrastructure.dao;

import edu.scnu.campuswall.infrastructure.dao.po.AuditPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.time.Instant;
import java.util.List;

@Mapper
public interface IAuditDao {
    int updateApprovedAuditResource(@Param("id") String id, @Param("resourceId") String resourceId);
    String getNewerApprovedProfileId(@Param("author") String author, @Param("submittedAt") Instant submittedAt);
    AuditPO getRecentAutomaticApproval(@Param("scene") String scene, @Param("hash") String hash,
            @Param("version") int version, @Param("since") Instant since);
    int updateOwnPostDraftDeleted(@Param("id") String id, @Param("author") String author, @Param("now") Instant now);
    boolean getPostPublicReference(@Param("postId") String postId);
    List<String> listDuePostAudits(@Param("now") Instant now, @Param("limit") int limit);
    int updateAuditClaim(@Param("id") String id, @Param("token") String token, @Param("now") Instant now, @Param("deadline") Instant deadline);
    int updateAuditProcessingResult(@Param("id") String id, @Param("token") String token, @Param("status") String status, @Param("reason") String reason, @Param("source") String source, @Param("now") Instant now);
    int updateAuditFailure(@Param("id") String id, @Param("token") String token, @Param("now") Instant now, @Param("retryAt") Instant retryAt);
    int updateExpiredAuditClaims(@Param("now") Instant now, @Param("limit") int limit);
    List<String> listOwnPostKeys(@Param("author") String author, @Param("offset") long offset, @Param("limit") int limit);
    List<AuditPO> listAuditsByIds(@Param("ids") List<String> ids);
    boolean getMediaPublicReference(@Param("mediaCode") String mediaCode);
    int insertAudit(@Param("row") AuditPO audit);
    AuditPO getAuditForUpdate(@Param("id") String id);
    int updateAuditDecision(@Param("id") String id, @Param("status") String status, @Param("reason") String reason, @Param("resourceId") String resourceId, @Param("now") Instant now);
    List<AuditPO> listAuditByAuthorAndStatus(@Param("authorId") String authorId, @Param("status") String status, @Param("offset") int offset, @Param("limit") int limit);
    long countAuditByAuthorAndStatus(@Param("authorId") String authorId, @Param("status") String status);
    long countRecentAuditByAuthor(@Param("authorId") String authorId, @Param("since") Instant since);
    long countRecentDuplicateAudit(@Param("authorId") String authorId, @Param("scene") String scene, @Param("hash") String hash, @Param("since") Instant since);
}
