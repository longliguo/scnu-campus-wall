package edu.scnu.campuswall.test.support;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditPolicyRepository;
import edu.scnu.campuswall.domain.audit.model.valobj.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
public class MemoryAuditPolicyRepository implements IAuditPolicyRepository {
 private volatile AuditSettingsVO settings = new AuditSettingsVO(true, true);
 @Override public AuditSettingsVO getSettings() { return settings; }
 @Override public void saveSettings(AuditSettingsVO value) { settings = value; }
 public List<AuditRuleVO> rules=List.of();
 public final Map<String,AuditConclusionVO> conclusions=new ConcurrentHashMap<String,AuditConclusionVO>();
 @Override public List<AuditRuleVO> listEnabledRules() {return rules;}
 @Override public AuditConclusionVO findConclusion(String scene,String hash,int version,Instant now) {
  AuditConclusionVO row=conclusions.get(scene+":"+hash);
  return row!=null && row.policyVersion()==version && row.expiresAt().isAfter(now) ? row : null;
 }
 @Override public void saveConclusion(AuditConclusionVO row,Instant now) {conclusions.put(row.scene()+":"+row.contentHash(),row);}
}
