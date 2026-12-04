package edu.scnu.campuswall.infrastructure.adapter.repository;
import com.alibaba.fastjson.JSON;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditPolicyRepository;
import edu.scnu.campuswall.domain.audit.model.valobj.*;
import edu.scnu.campuswall.infrastructure.dao.IAuditPolicyDao;
import edu.scnu.campuswall.infrastructure.dao.po.*;
import java.time.Instant;
import java.util.List;
import java.util.ArrayList;
@org.springframework.stereotype.Repository
public class MysqlAuditPolicyRepository implements IAuditPolicyRepository {
 private final IAuditPolicyDao dao;
 public MysqlAuditPolicyRepository(IAuditPolicyDao dao) { this.dao=dao; }
 @Override public AuditSettingsVO getSettings() {
  AuditSettingsPO row = dao.getAuditSettings();
  if (row == null) throw new IllegalStateException("审核配置缺失，请执行数据库迁移");
  return new AuditSettingsVO(row.getAliyunEnabled(), row.getBailianEnabled());
 }
 @Override public void saveSettings(AuditSettingsVO value) {
  if (dao.updateAuditSettings(value.aliyunEnabled(), value.bailianEnabled()) == 0 && dao.getAuditSettings() == null)
   throw new IllegalStateException("审核配置保存失败");
 }
 @Override @org.springframework.transaction.annotation.Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
 public List<AuditRuleVO> listEnabledRules() {
  List<AuditRuleVO> rules=new ArrayList<AuditRuleVO>();
  for (AuditPhrasePO row : dao.listEnabledPhrases()) rules.add(new AuditRuleVO(List.of(row.getPhrase()),"REJECT"));
  for (AuditTemplatePO row : dao.listEnabledTemplates()) rules.add(new AuditRuleVO(JSON.parseArray(row.getRequiredParts(),String.class),"REJECT", "ADVERTISING_TEMPLATE"));
  return List.copyOf(rules);
 }
 @Override public AuditConclusionVO findConclusion(String scene,String hash,int version,Instant now) {
  AuditConclusionPO row=dao.getValidConclusion(scene,hash,version,now);
  return row==null ? null : new AuditConclusionVO(row.getScene(),row.getContentHash(),row.getPolicyVersion(),row.getStatus(),row.getReason(),row.getSource(),row.getExpiresAt());
 }
 @Override public void saveConclusion(AuditConclusionVO value,Instant now) {
  AuditConclusionPO row=new AuditConclusionPO();
  row.setScene(value.scene());row.setContentHash(value.contentHash());row.setPolicyVersion(value.policyVersion());
  row.setStatus(value.status());row.setReason(value.reason());row.setSource(value.source());row.setExpiresAt(value.expiresAt());
  row.setEnabled(true);row.setCreateTime(now);row.setUpdateTime(now);dao.insertConclusion(row);
 }
}
