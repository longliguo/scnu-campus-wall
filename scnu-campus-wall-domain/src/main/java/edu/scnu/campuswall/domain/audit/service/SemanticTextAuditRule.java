package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.adapter.port.ISemanticAuditPort;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.model.valobj.TextAuditContextVO;

/** 低成本语义检查在通用安全服务之前执行。 */
public final class SemanticTextAuditRule implements ITextAuditRule {
    private final ISemanticAuditPort port;
    public SemanticTextAuditRule(ISemanticAuditPort port) { this.port = port; }
    @Override public AuditResultVO check(TextAuditContextVO context) { return context.settings().bailianEnabled() ? checkResult(context) : AuditResultVO.next(); }
    private AuditResultVO checkResult(TextAuditContextVO context) {
        AuditResultVO result = port.check(context.audit());
        return new AuditResultVO(result.decision(), result.reason(), result.decision() == edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO.CONTINUE ? null : "BAILIAN");
    }
}
