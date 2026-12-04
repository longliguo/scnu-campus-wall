package edu.scnu.campuswall.domain.audit.model.valobj;
import java.util.List;
/** 内存中的有效规则；广告片段全部匹配才命中。 */
public record AuditRuleVO(List<String> parts, String action, String source) {
 public AuditRuleVO(List<String> parts, String action) { this(parts, action, parts.size() == 1 ? "PROHIBITED_PHRASE" : "ADVERTISING_TEMPLATE"); }
 public AuditRuleVO { parts = List.copyOf(parts); }
}
