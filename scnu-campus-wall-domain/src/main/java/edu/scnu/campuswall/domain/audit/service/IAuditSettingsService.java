package edu.scnu.campuswall.domain.audit.service;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO;
public interface IAuditSettingsService {
 boolean aliyunConfigured(String admin);
 boolean bailianConfigured(String admin);
 AuditSettingsVO get(String admin);
 void save(String admin, AuditSettingsVO settings);
}
