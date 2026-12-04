package edu.scnu.campuswall.infrastructure.adapter.port;
import edu.scnu.campuswall.domain.audit.adapter.port.IAuditConfigurationPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
@Component
public class AuditConfigurationPort implements IAuditConfigurationPort {
 private final boolean aliyun;
 private final boolean bailian;
 public AuditConfigurationPort(@Value("${campus.audit.aliyun.access-key-id:}") String id,
  @Value("${campus.audit.aliyun.access-key-secret:}") String secret,
  @Value("${campus.audit.qwen.api-key:}") String key, @Value("${campus.audit.qwen.model:}") String model) {
  aliyun=!id.isBlank()&&!secret.isBlank(); bailian=!key.isBlank()&&!model.isBlank();
 }
 @Override public boolean aliyunConfigured(){return aliyun;}
 @Override public boolean bailianConfigured(){return bailian;}
}
