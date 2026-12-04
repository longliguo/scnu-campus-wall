package edu.scnu.campuswall.trigger.http.admin;
import edu.scnu.campuswall.api.dto.admin.AuditSettingsRequestDTO;
import edu.scnu.campuswall.api.dto.admin.AuditSettingsResponseDTO;
import edu.scnu.campuswall.domain.audit.service.IAuditSettingsService;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/admin/v1/audits/settings")
public class AdminAuditSettingsController {
 private final IAuditSettingsService settings;
 public AdminAuditSettingsController(IAuditSettingsService settings) {this.settings=settings;}
 @GetMapping public AuditSettingsResponseDTO get(@AuthenticationPrincipal AdminPrincipal admin) {
  AuditSettingsVO value=settings.get(admin.id());
  return new AuditSettingsResponseDTO(value.aliyunEnabled(),value.bailianEnabled(),settings.aliyunConfigured(admin.id()),settings.bailianConfigured(admin.id()));
 }
 @PutMapping public void save(@AuthenticationPrincipal AdminPrincipal admin,@RequestBody AuditSettingsRequestDTO request) {
  if(request.aliyunEnabled()==null||request.bailianEnabled()==null) throw BusinessException.invalid("请设置两个审核开关");
  settings.save(admin.id(),new AuditSettingsVO(request.aliyunEnabled(),request.bailianEnabled()));
 }
}
