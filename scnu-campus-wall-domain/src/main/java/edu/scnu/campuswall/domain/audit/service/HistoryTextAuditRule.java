package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.model.valobj.TextAuditContextVO;
import java.util.Optional;
import java.util.function.Function;

/** 查询方必须同时匹配原文、场景和规则版本，不能使用检测副本复用结果。 */
public final class HistoryTextAuditRule implements ITextAuditRule {
    private final Function<TextAuditContextVO, Optional<AuditResultVO>> lookup;

    public HistoryTextAuditRule(Function<TextAuditContextVO, Optional<AuditResultVO>> lookup) {
        this.lookup = lookup;
    }

    @Override
    public AuditResultVO check(TextAuditContextVO content) {
        AuditResultVO result = lookup.apply(content).orElseGet(AuditResultVO::next);
        return new AuditResultVO(result.decision(), result.reason(), result.decision() == edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO.CONTINUE ? null : "HISTORY");
    }
}
