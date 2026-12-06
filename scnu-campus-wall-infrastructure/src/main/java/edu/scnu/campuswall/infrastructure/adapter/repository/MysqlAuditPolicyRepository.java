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
 private final edu.scnu.campuswall.infrastructure.dao.ISystemConfigDao config;
 private static final String ALIYUN_ENABLED = "audit.aliyun.enabled";
 private static final String BAILIAN_ENABLED = "audit.bailian.enabled";
 public MysqlAuditPolicyRepository(IAuditPolicyDao dao, edu.scnu.campuswall.infrastructure.dao.ISystemConfigDao config) {
  this.dao=dao; this.config=config;
 }
 @Override @org.springframework.transaction.annotation.Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
 public AuditSettingsVO getSettings() {
  List<SystemConfigPO> rows = config.listAuditConfigs();
  return new AuditSettingsVO(readSwitch(rows, ALIYUN_ENABLED), readSwitch(rows, BAILIAN_ENABLED));
 }
 private boolean readSwitch(List<SystemConfigPO> rows, String key) {
  String value = rows.stream().filter((SystemConfigPO row) -> key.equals(row.getConfigKey()))
   .map(SystemConfigPO::getConfigValue).findFirst().orElseThrow(() -> new IllegalStateException("审核配置缺失，请执行数据库迁移"));
  if (!"true".equals(value) && !"false".equals(value)) throw new IllegalStateException("审核开关配置值无效");
  return Boolean.parseBoolean(value);
 }
 @Override @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
 public void saveSettings(AuditSettingsVO value) {
  // 两个开关在同一事务内保存；允许重复保存相同值。
  getSettings();
  config.updateSystemConfig(ALIYUN_ENABLED, Boolean.toString(value.aliyunEnabled()));
  config.updateSystemConfig(BAILIAN_ENABLED, Boolean.toString(value.bailianEnabled()));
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
