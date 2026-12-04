package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditPolicyRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.service.impl.AuditServiceImpl;
import java.time.Clock;

/** 仅测试隔离真实付费服务，正式代码必须注入实际适配器。 */
public final class TestAuditServices {
    private TestAuditServices() {}
    public static AuditServiceImpl create(IAuditRepository audits, IAuditPolicyRepository policy) {
        return create(audits, policy, Clock.systemUTC());
    }
    public static AuditServiceImpl create(IAuditRepository audits, IAuditPolicyRepository policy, Clock clock) {
        return new AuditServiceImpl(audits, policy, (AuditEntity audit) -> AuditResultVO.next(),
                (AuditEntity audit) -> AuditResultVO.next(), clock);
    }
}
