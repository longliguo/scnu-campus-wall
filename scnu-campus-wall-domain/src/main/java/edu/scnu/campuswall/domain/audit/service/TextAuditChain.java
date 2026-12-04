package edu.scnu.campuswall.domain.audit.service;

import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.model.valobj.TextAuditContextVO;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/** 规则顺序由装配方显式给定；无结论由调用方转人工审核。 */
public final class TextAuditChain {
    private final List<ITextAuditRule> rules;

    public TextAuditChain(List<ITextAuditRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public AuditResultVO check(String scene, String text, String ruleVersion) {
        return check(scene, text, ruleVersion, null, new edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO(true, true));
    }

    public AuditResultVO check(edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit) {
        return check(audit, new edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO(true, true));
    }

    public AuditResultVO check(edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit,
            edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO settings) {
        return check(audit.scene(), audit.text(), Integer.toString(audit.ruleVersion()), audit, settings);
    }

    private AuditResultVO check(String scene, String text, String ruleVersion,
            edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit, edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO settings) {
        String original = text == null ? "" : text;
        String normalized = Normalizer.normalize(original, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        TextAuditContextVO context = new TextAuditContextVO(scene, original, normalized, ruleVersion, audit, settings);
        for (ITextAuditRule rule : rules) {
            AuditResultVO result = rule.check(context);
            if (result.decision() != AuditDecisionEnumVO.CONTINUE) {
                return result;
            }
        }
        return AuditResultVO.next();
    }
}
