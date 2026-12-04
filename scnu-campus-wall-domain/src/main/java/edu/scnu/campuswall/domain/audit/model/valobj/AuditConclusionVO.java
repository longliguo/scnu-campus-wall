package edu.scnu.campuswall.domain.audit.model.valobj;
import java.time.Instant;
/** 仅表达有明确结论的高成本审核结果，不保存规则命中或异常。 */
public record AuditConclusionVO(String scene, String contentHash, int policyVersion,
 String status, String reason, String source, Instant expiresAt) { }
