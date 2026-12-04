package edu.scnu.campuswall.test;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.*;
import edu.scnu.campuswall.domain.audit.service.impl.AuditServiceImpl;
import edu.scnu.campuswall.test.support.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AuditSettingsTest {
 @Test void switchesAreIndependentAndNeverApproveContent() {
  for(boolean aliyun:List.of(false,true)) for(boolean bailian:List.of(false,true)) {
   MemoryAuditPolicyRepository policy=new MemoryAuditPolicyRepository();
   policy.saveSettings(new AuditSettingsVO(aliyun,bailian));
   List<String> calls=new ArrayList<String>();
   AuditServiceImpl service=new AuditServiceImpl(new MemoryAuditRepository((String id)->false),policy,
    (AuditEntity audit)->{calls.add("bailian");return AuditResultVO.next();},
    (AuditEntity audit)->{calls.add("aliyun");return AuditResultVO.next();},new MutableAuditClock());
   AuditEntity draft=service.queuePost("user","text","[]","[]","hash","post");
   assertEquals("PENDING",service.evaluate(draft).status());
   assertEquals(bailian,calls.contains("bailian"));assertEquals(aliyun,calls.contains("aliyun"));
   assertEquals(new AuditSettingsVO(aliyun,bailian),policy.getSettings());
  }
 }
 @Test void changingSettingsDoesNotAlterAnAuditAlreadyRunning() {
  MemoryAuditPolicyRepository policy=new MemoryAuditPolicyRepository();
  List<String> calls=new ArrayList<String>();
  AuditServiceImpl service=new AuditServiceImpl(new MemoryAuditRepository((String id)->false),policy,
   (AuditEntity audit)->{policy.saveSettings(new AuditSettingsVO(false,false));return AuditResultVO.next();},
   (AuditEntity audit)->{calls.add("aliyun");return AuditResultVO.next();},new MutableAuditClock());
  AuditEntity draft=service.queuePost("user","text","[]","[]","hash","post");
  service.evaluate(draft);assertEquals(List.of("aliyun"),calls);
  calls.clear();service.evaluate(draft);assertTrue(calls.isEmpty());
 }
}
