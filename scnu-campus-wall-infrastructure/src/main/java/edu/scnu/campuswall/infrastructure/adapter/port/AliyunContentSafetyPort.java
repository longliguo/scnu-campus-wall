package edu.scnu.campuswall.infrastructure.adapter.port;

import com.alibaba.fastjson.JSON;
import edu.scnu.campuswall.domain.audit.adapter.port.IContentSafetyPort;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.infrastructure.aliyun.AliyunContentSafetyClient;
import java.util.List;
import java.util.Map;
import edu.scnu.campuswall.infrastructure.aliyun.dto.AliyunModerationResultDTO;
import org.springframework.stereotype.Component;

@Component
public class AliyunContentSafetyPort implements IContentSafetyPort {
    private static final Map<String, String> LABEL_REASONS = Map.ofEntries(
            Map.entry("pt_to_sites", "疑似站外引流"),
            Map.entry("pt_to_contact", "疑似广告引流"),
            Map.entry("pt_by_recruitment", "疑似兼职广告引流"),
            Map.entry("pornographic_adult", "疑似色情内容"),
            Map.entry("sexual_terms", "疑似性健康内容"),
            Map.entry("sexual_suggestive", "疑似低俗内容"),
            Map.entry("inappropriate_profanity", "疑似攻击辱骂"),
            Map.entry("inappropriate_oral", "疑似低俗口头语"),
            Map.entry("inappropriate_discrimination", "疑似歧视内容"),
            Map.entry("inappropriate_ethics", "疑似不良价值观内容"),
            Map.entry("inappropriate_superstition", "疑似迷信内容"),
            Map.entry("inappropriate_nonsense", "疑似无意义灌水"),
            Map.entry("contraband_drug", "疑似毒品相关内容"),
            Map.entry("contraband_gambling", "疑似赌博内容"),
            Map.entry("contraband_act", "疑似违禁行为"),
            Map.entry("contraband_entity", "疑似违禁物品"),
            Map.entry("violent_extremist", "疑似极端主义内容"),
            Map.entry("violent_incidents", "疑似极端主义内容"),
            Map.entry("violent_weapons", "疑似武器相关内容"),
            Map.entry("political_figure", "疑似涉政内容"),
            Map.entry("political_entity", "疑似涉政内容"),
            Map.entry("political_n", "疑似涉政内容"),
            Map.entry("political_p", "疑似涉政禁宣内容"),
            Map.entry("political_a", "疑似涉政内容"),
            Map.entry("religion_b", "疑似宗教相关内容"),
            Map.entry("religion_t", "疑似宗教相关内容"),
            Map.entry("religion_c", "疑似宗教相关内容"),
            Map.entry("religion_i", "疑似宗教相关内容"),
            Map.entry("religion_h", "疑似宗教相关内容"),
            Map.entry("ad_compliance", "疑似违规广告"),
            Map.entry("customized", "疑似违禁内容"),
            Map.entry("pornographic_adultContent", "疑似色情内容"),
            Map.entry("sexual_partialNudity", "疑似低俗内容"),
            Map.entry("contraband_gamble", "疑似赌博内容"),
            Map.entry("pt_logotoSocialNetwork", "疑似站外引流"));
    private final AliyunContentSafetyClient client;
    private final IMediaService media;
    public AliyunContentSafetyPort(AliyunContentSafetyClient client, IMediaService media) {
        this.client = client; this.media = media;
    }
    @Override public AuditResultVO check(AuditEntity audit) {
        AuditResultVO result = convert(client.checkText(audit.scene(), audit.text()));
        if (result.decision() != AuditDecisionEnumVO.CONTINUE) return result;
        List<String> images = JSON.parseArray(audit.imagesJson(), String.class);
        for (String image : images) {
            media.requireOwner(image, audit.authorId());
            result = convert(client.checkImage(media.get(image).bytes()));
            if (result.decision() != AuditDecisionEnumVO.CONTINUE) return result;
        }
        return new AuditResultVO(AuditDecisionEnumVO.APPROVED, "文本及全部图片审核通过");
    }

    private static AuditResultVO convert(AliyunModerationResultDTO result) {
        return switch (result.suggestion()) {
            case "Pass" -> AuditResultVO.next();
            case "Block" -> new AuditResultVO(AuditDecisionEnumVO.REJECTED, reason(result.labels()));
            case "Review" -> new AuditResultVO(AuditDecisionEnumVO.REVIEW, "内容需要进一步审核");
            default -> new AuditResultVO(AuditDecisionEnumVO.REVIEW, "审核暂时不可用，等待人工审核");
        };
    }
    private static String reason(List<String> labels) {
        String reasons = labels.stream().map(LABEL_REASONS::get).filter(java.util.Objects::nonNull)
                .distinct().limit(3).collect(java.util.stream.Collectors.joining("、"));
        return reasons.isEmpty() ? "内容不符合发布规范" : reasons;
    }

}
