package edu.scnu.campuswall.domain.audit.model.valobj;

/** 单项规则的决定；继续检查不代表内容安全。 */
public enum AuditDecisionEnumVO {
    CONTINUE, REVIEW, APPROVED, REJECTED
}
