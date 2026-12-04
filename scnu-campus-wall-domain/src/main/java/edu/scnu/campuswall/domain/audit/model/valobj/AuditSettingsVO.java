package edu.scnu.campuswall.domain.audit.model.valobj;
/** 两个开关独立控制付费节点，关闭不等于批准发布。 */
public record AuditSettingsVO(boolean aliyunEnabled, boolean bailianEnabled) {}
