package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.domain.audit.adapter.port.ISemanticAuditPort;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.infrastructure.gateway.QwenAuditClient;
import org.springframework.stereotype.Component;
import com.alibaba.fastjson.JSON;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Component
public class QwenSemanticAuditPort implements ISemanticAuditPort {
    private final QwenAuditClient client;
    private final IMediaService media;
    public QwenSemanticAuditPort(QwenAuditClient client, IMediaService media) {
        this.client = client;
        this.media = media;
    }
    @Override public AuditResultVO check(AuditEntity audit) {
        List<String> images = JSON.parseArray(audit.imagesJson(), String.class);
        List<String> imageDataUrls = new ArrayList<String>();
        long totalBytes = 0;
        for (String image : images) {
            media.requireOwner(image, audit.authorId());
            MediaEntity attachment = media.get(image);
            totalBytes += attachment.bytes().length;
            // 不截断图片列表；超过送审预算时交人工，不能把部分检查当作完整通过。
            if (attachment.bytes().length == 0 || attachment.bytes().length > 10 * 1024 * 1024
                    || totalBytes > 20 * 1024 * 1024) {
                return new AuditResultVO(AuditDecisionEnumVO.REVIEW, "图片超出图文审核限制，转人工审核");
            }
            imageDataUrls.add("data:" + attachment.type() + ";base64,"
                    + Base64.getEncoder().encodeToString(attachment.bytes()));
        }
        return switch (client.check(audit.scene(), audit.text(), imageDataUrls)) {
            // REVIEW 表示语境不确定，交由后续安全节点继续判定；服务失败仍转人工。
            case "PASS" -> new AuditResultVO(AuditDecisionEnumVO.APPROVED, "图文审核通过");
            case "REVIEW" -> AuditResultVO.next();
            case "BLOCK" -> new AuditResultVO(AuditDecisionEnumVO.REJECTED, "校园语义审核发现违规内容");
            default -> new AuditResultVO(AuditDecisionEnumVO.REVIEW, "校园语义审核不可用，转人工审核");
        };
    }
}
