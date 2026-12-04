package edu.scnu.campuswall.domain.audit.service.impl;
import edu.scnu.campuswall.domain.audit.service.IAuditSettingsService;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditPolicyRepository;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import org.springframework.stereotype.Service;
@Service
public class AuditSettingsServiceImpl implements IAuditSettingsService {
 private final edu.scnu.campuswall.domain.audit.adapter.port.IAuditConfigurationPort config;
 private final IAuditPolicyRepository policy;
 private final IAdminAccountService admins;
 public AuditSettingsServiceImpl(IAuditPolicyRepository policy, IAdminAccountService admins, edu.scnu.campuswall.domain.audit.adapter.port.IAuditConfigurationPort config) {this.policy=policy;this.admins=admins;this.config=config;}
 @Override public boolean aliyunConfigured(String admin) { admins.requireAdmin(admin); return config.aliyunConfigured(); }
 @Override public boolean bailianConfigured(String admin) { admins.requireAdmin(admin); return config.bailianConfigured(); }
 @Override public AuditSettingsVO get(String admin) { admins.requireAdmin(admin); return policy.getSettings(); }
 @Override public void save(String admin, AuditSettingsVO settings) { admins.requireAdmin(admin); policy.saveSettings(settings); }
}
