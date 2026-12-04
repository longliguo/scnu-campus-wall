package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.adapter.port.IContentSafetyPort;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.model.valobj.TextAuditContextVO;

/** 通用文本与图片安全检查。 */
public final class ContentSafetyTextAuditRule implements ITextAuditRule {
    private final IContentSafetyPort port;
    public ContentSafetyTextAuditRule(IContentSafetyPort port) { this.port = port; }
    @Override public AuditResultVO check(TextAuditContextVO context) { return context.settings().aliyunEnabled() ? checkResult(context) : AuditResultVO.next(); }
    private AuditResultVO checkResult(TextAuditContextVO context) {
        AuditResultVO result = port.check(context.audit());
        return new AuditResultVO(result.decision(), result.reason(), result.decision() == edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO.CONTINUE ? null : "ALIYUN");
    }
}
