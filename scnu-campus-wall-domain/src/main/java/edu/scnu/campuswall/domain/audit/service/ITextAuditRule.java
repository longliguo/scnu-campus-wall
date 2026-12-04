package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.model.valobj.TextAuditContextVO;

/** 每个实现只负责一项审核规则，不负责内容预处理或调用下一项。 */
public interface ITextAuditRule {
    AuditResultVO check(TextAuditContextVO content);
}
