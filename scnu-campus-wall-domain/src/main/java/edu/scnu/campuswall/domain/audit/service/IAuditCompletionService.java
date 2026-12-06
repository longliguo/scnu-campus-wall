package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import java.time.Instant;

/** 在业务事务内落地机器判定及获批内容。 */
public interface IAuditCompletionService {
    void complete(AuditEntity result, String token, Instant now);
}
