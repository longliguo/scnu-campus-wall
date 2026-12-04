package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.domain.audit.adapter.port.ISemanticAuditPort;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.infrastructure.gateway.QwenAuditClient;
import org.springframework.stereotype.Component;

@Component
public class QwenSemanticAuditPort implements ISemanticAuditPort {
    private final QwenAuditClient client;
    public QwenSemanticAuditPort(QwenAuditClient client) { this.client = client; }
    @Override public AuditResultVO check(AuditEntity audit) {
        return switch (client.check(audit.scene(), audit.text())) {
            // REVIEW 表示语境不确定，交由后续安全节点继续判定；服务失败仍转人工。
            case "PASS", "REVIEW" -> AuditResultVO.next();
            case "BLOCK" -> new AuditResultVO(AuditDecisionEnumVO.REJECTED, "校园语义审核发现违规内容");
            default -> new AuditResultVO(AuditDecisionEnumVO.REVIEW, "校园语义审核不可用，转人工审核");
        };
    }
}
