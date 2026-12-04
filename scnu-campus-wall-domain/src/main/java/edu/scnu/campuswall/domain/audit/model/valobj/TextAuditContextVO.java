package edu.scnu.campuswall.domain.audit.model.valobj;

/** 原文用于精确历史匹配，检测副本只供规则检查。 */
public record TextAuditContextVO(String scene, String original, String normalized, String ruleVersion,
        edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit, AuditSettingsVO settings) {
    public TextAuditContextVO(String scene, String original, String normalized, String ruleVersion) {
        this(scene, original, normalized, ruleVersion, null, new AuditSettingsVO(true, true));
    }
}
