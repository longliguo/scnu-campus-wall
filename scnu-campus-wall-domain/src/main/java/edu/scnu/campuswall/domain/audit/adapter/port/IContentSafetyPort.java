package edu.scnu.campuswall.domain.audit.adapter.port;

import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;

/** 检查正文和全部附件，无法确认时转人工，不返回自动批准。 */
public interface IContentSafetyPort {
    AuditResultVO check(AuditEntity audit);
}
