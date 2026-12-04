package edu.scnu.campuswall.domain.audit.model.valobj;

public record AuditResultVO(AuditDecisionEnumVO decision, String reason, String source) {
    public AuditResultVO(AuditDecisionEnumVO decision, String reason) { this(decision, reason, null); }
    public static AuditResultVO next() {
        return new AuditResultVO(AuditDecisionEnumVO.CONTINUE, "");
    }
}
