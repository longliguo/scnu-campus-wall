package edu.scnu.campuswall.domain.audit.adapter.repository;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import java.time.Instant;
import java.util.List;

/** 领取令牌隔离超时前后的执行者，结果仅允许当前领取者写回。 */
public interface IAuditProcessingRepository {
    List<String> listDuePostIds(Instant now, int limit);
    boolean claim(String id, String token, Instant now, Instant deadline);
    boolean complete(AuditEntity result, String token, Instant now);
    void fail(String id, String token, Instant now, Instant retryAt);
    void recover(Instant now, int limit);
}
