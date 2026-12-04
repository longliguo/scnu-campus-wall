package edu.scnu.campuswall.domain.audit.adapter.repository;
import edu.scnu.campuswall.domain.audit.model.valobj.*;
import java.time.Instant;
import java.util.List;
public interface IAuditPolicyRepository {
 AuditSettingsVO getSettings();
 void saveSettings(AuditSettingsVO settings);
 List<AuditRuleVO> listEnabledRules();
 AuditConclusionVO findConclusion(String scene, String hash, int policyVersion, Instant now);
 void saveConclusion(AuditConclusionVO conclusion, Instant now);
}
