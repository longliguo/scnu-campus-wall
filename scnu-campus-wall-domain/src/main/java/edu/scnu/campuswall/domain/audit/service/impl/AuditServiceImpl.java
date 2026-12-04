package edu.scnu.campuswall.domain.audit.service.impl;

import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO;
import edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO;
import edu.scnu.campuswall.domain.audit.service.*;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.NumberedPageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** 业务用例须先锁定提交用户，保证频率检查和写入不可被并发绕过。 */
@Service
public class AuditServiceImpl implements IAuditService {
    private static final int POLICY_VERSION = 2;
    private final IAuditRepository audits;
    private final java.time.Clock clock;
    private final edu.scnu.campuswall.domain.audit.adapter.repository.IAuditPolicyRepository policy;
    private volatile TextAuditChain textChain;
    private final edu.scnu.campuswall.domain.audit.adapter.port.ISemanticAuditPort semantic;
    private final edu.scnu.campuswall.domain.audit.adapter.port.IContentSafetyPort safety;

    @org.springframework.beans.factory.annotation.Autowired
    public AuditServiceImpl(IAuditRepository audits,
            edu.scnu.campuswall.domain.audit.adapter.repository.IAuditPolicyRepository policy,
            edu.scnu.campuswall.domain.audit.adapter.port.ISemanticAuditPort semantic,
            edu.scnu.campuswall.domain.audit.adapter.port.IContentSafetyPort safety) {
        this(audits, policy, semantic, safety, java.time.Clock.systemUTC());
    }

    public AuditServiceImpl(IAuditRepository audits,
            edu.scnu.campuswall.domain.audit.adapter.repository.IAuditPolicyRepository policy,
            edu.scnu.campuswall.domain.audit.adapter.port.ISemanticAuditPort semantic,
            edu.scnu.campuswall.domain.audit.adapter.port.IContentSafetyPort safety, java.time.Clock clock) {
        this.clock = clock;
        this.audits = audits;
        this.policy = policy;
        this.semantic = semantic;
        this.safety = safety;
        refreshRules();
    }

    /** Replace the entire snapshot only after all loaded rules validate. */
    public void refreshRules() {
        textChain = new TextAuditChain(List.of(new ConfiguredTextAuditRule(policy.listEnabledRules()),
                new HistoryTextAuditRule((edu.scnu.campuswall.domain.audit.model.valobj.TextAuditContextVO context) -> {
                    edu.scnu.campuswall.domain.audit.model.valobj.AuditConclusionVO conclusion = policy.findConclusion(
                            context.scene(), context.audit().contentHash(), context.audit().ruleVersion(), clock.instant());
                    if (conclusion == null) return java.util.Optional.empty();
                    return java.util.Optional.of(new AuditResultVO("REJECTED".equals(conclusion.status())
                            ? AuditDecisionEnumVO.REJECTED : AuditDecisionEnumVO.REVIEW,
                            "REJECTED".equals(conclusion.status()) ? conclusion.reason() : "历史通过，等待人工确认"));
                }), new SemanticTextAuditRule(semantic), new ContentSafetyTextAuditRule(safety)));
    }

    @Override
    public boolean isPublicMedia(String mediaCode) {
        return audits.isPublicMedia(mediaCode);
    }

    @Override
    public boolean isPublicPost(String postId) { return audits.isPublicPost(postId); }

    @Override
    public AuditEntity queuePost(String author, String text, String imagesJson, String payload, String hash, String postId) {
        Instant now = clock.instant();
        if (audits.countRecentByAuthor(author, now.minusSeconds(10)) > 0) {
            throw BusinessException.invalid("提交过于频繁，请稍后重试");
        }
        if (audits.existsRecentDuplicate(author, "POST", hash, now.minusSeconds(60))) {
            throw BusinessException.invalid("请勿重复提交相同内容");
        }
        AuditEntity audit = new AuditEntity(UUID.randomUUID().toString(), "POST", author, text, imagesJson, payload,
                "WAITING", "", postId, POLICY_VERSION, hash, now, now);
        audits.insert(audit);
        return audit;
    }

    @Override
    public AuditEntity evaluate(AuditEntity audit) {
        AuditResultVO result = textChain.check(audit, policy.getSettings());
        String status = result.decision() == AuditDecisionEnumVO.REJECTED ? "REJECTED" : "PENDING";
        String reason = result.reason();
        return new AuditEntity(audit.id(), audit.scene(), audit.authorId(), audit.text(), audit.imagesJson(), audit.payload(),
                status, reason, audit.resourceId(), audit.ruleVersion(), audit.contentHash(), audit.createTime(), audit.updateTime(), result.source());
    }

    @Override
    public AuditEntity submitDraft(String author, String scene, String text, String imagesJson, String payload, String hash) {
        if (!Set.of("POST", "COMMENT", "PROFILE").contains(scene)) {
            throw BusinessException.invalid("审核场景无效");
        }
        Instant now = clock.instant();
        if (audits.countRecentByAuthor(author, now.minusSeconds(10)) > 0) {
            throw BusinessException.invalid("提交过于频繁，请稍后重试");
        }
        if (audits.existsRecentDuplicate(author, scene, hash, now.minusSeconds(60))) {
            throw BusinessException.invalid("请勿重复提交相同内容");
        }
        AuditEntity draft = new AuditEntity(UUID.randomUUID().toString(), scene, author, text, imagesJson, payload,
                "WAITING", "", null, POLICY_VERSION, hash, now, now);
        audits.insert(draft);
        return draft;
    }

    @Override
    public void rememberDecision(AuditEntity audit, String status, String reason) {
        if (!Set.of("APPROVED", "REJECTED").contains(status)) {
            throw BusinessException.invalid("Invalid final audit decision");
        }
        Instant now = clock.instant();
        policy.saveConclusion(new edu.scnu.campuswall.domain.audit.model.valobj.AuditConclusionVO(
                audit.scene(), audit.contentHash(), audit.ruleVersion(), status, reason == null ? "" : reason,
                "MANUAL", now.plus(java.time.Duration.ofDays(30))), now);
    }

    @Override
    public NumberedPageVO<AuditEntity> list(String author, String status, int page, int size) {
        if (status != null && !Set.of("WAITING", "PROCESSING", "PENDING", "APPROVED", "REJECTED", "ERROR").contains(status)) {
            throw BusinessException.invalid("审核状态无效");
        }
        long offsetValue = Pagination.offset(page, size);
        if (offsetValue > Integer.MAX_VALUE) throw BusinessException.invalid("页码过大");
        int offset = (int) offsetValue;
        return new NumberedPageVO<>(audits.listByAuthorAndStatus(author, status, offset, size),
                audits.countByAuthorAndStatus(author, status));
    }

    @Override
    public AuditEntity lock(String id) {
        AuditEntity audit = audits.lockById(id);
        if (audit == null) throw BusinessException.missing("审核记录不存在");
        return audit;
    }

    @Override
    public void recordDecision(String id, String status, String reason, String resourceId) {
        if (!Set.of("APPROVED", "REJECTED").contains(status)) throw BusinessException.invalid("审核状态无效");
        if (reason != null && reason.length() > 500) throw BusinessException.invalid("审核原因最多500字");
        if ("REJECTED".equals(status) && (reason == null || reason.isBlank())) {
            throw BusinessException.invalid("请填写拒绝原因");
        }
        if (!audits.updateDecision(id, status, reason == null ? "" : reason.strip(), resourceId, clock.instant())) {
            throw BusinessException.invalid("该记录已处理，请刷新列表");
        }
    }
}
