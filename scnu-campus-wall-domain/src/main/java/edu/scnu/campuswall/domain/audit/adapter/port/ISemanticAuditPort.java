package edu.scnu.campuswall.domain.audit.adapter.port;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;

/** 校园语义审核；无风险仅表示继续，不能直接批准发布。 */
public interface ISemanticAuditPort {
    AuditResultVO check(AuditEntity audit);
}
