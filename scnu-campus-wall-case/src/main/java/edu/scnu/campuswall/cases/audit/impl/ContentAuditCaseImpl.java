package edu.scnu.campuswall.cases.audit.impl;

import edu.scnu.campuswall.domain.audit.service.IAuditCompletionService;
import com.alibaba.fastjson.JSON;
import edu.scnu.campuswall.cases.audit.IContentAuditCase;
import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.service.ICategoryService;
import edu.scnu.campuswall.domain.post.service.IMediaService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.domain.profile.service.IProfileRemovalService;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.NumberedPageVO;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.time.Instant;
import java.util.ArrayList;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 帖子提交即落库；评论与资料在机器或人工审批通过后写入业务表。 */
@Service
public class ContentAuditCaseImpl implements IContentAuditCase, IAuditCompletionService {
    private final IAuditService audits;
    private final IPostService posts;
    private final ICategoryService categories;
    private final IProfileService profiles;
    private final IProfileRemovalService profileLocks;
    private final IMediaService media;
    private final IInteractionCase interactions;
    private final IInteractionService comments;
    private final IAdminAccountService admins;

    public ContentAuditCaseImpl(IAuditService audits, IPostService posts, ICategoryService categories,
            IProfileService profiles, IProfileRemovalService profileLocks, IMediaService media,
            IInteractionCase interactions, IInteractionService comments, IAdminAccountService admins) {
        this.audits = audits;
        this.posts = posts;
        this.categories = categories;
        this.profiles = profiles;
        this.profileLocks = profileLocks;
        this.media = media;
        this.interactions = interactions;
        this.comments = comments;
        this.admins = admins;
    }

    @Override
    @Transactional
    public AuditEntity submit(String user, String scene, String text, List<String> images, String category,
            String contactType, String contactAccount, String postId, String parentId) {
        profileLocks.lockUsers(List.of(user));
        ProfileEntity profile = profiles.lock(user);
        profile.requireActive();
        List<String> attachments = images == null ? List.of() : List.copyOf(images);
        String body = text == null ? "" : text.strip();
        List<String> parameters = List.of(empty(category), empty(contactType), empty(contactAccount), empty(postId), empty(parentId));
        PostAggregate submittedPost = null;
        if ("PROFILE".equals(scene)) {
            body = text == null ? profile.nickname() : body;
            profile.withDetails(body, attachments.isEmpty() ? "" : attachments.get(0));
            if (attachments.size() > 1) throw BusinessException.invalid("头像只能选择一张图片");
        } else if ("POST".equals(scene)) {
            submittedPost = PostAggregate.publish(user, categories.require(category), body, attachments, contactType, contactAccount);
        } else if ("COMMENT".equals(scene)) {
            posts.get(postId);
            if (parentId != null && !parentId.isEmpty()) comments.requireReplyTarget(postId, parentId);
            CommentEntity.create(postId, user, null, parentId, body, attachments);
        } else {
            throw BusinessException.invalid("审核场景无效");
        }
        ArrayList<String> fingerprint = new ArrayList<String>(List.of(scene, body));
        fingerprint.addAll(parameters);
        // 图片按实际字节计算摘要，不能仅凭可变的文件名或相同文字复用通过结果。
        for (String image : attachments) {
            media.requireOwner(image, user);
            String imageHash = DigestUtils.sha256Hex(media.get(image).bytes());
            fingerprint.add(imageHash);
        }
        String hash = DigestUtils.sha256Hex(JSON.toJSONString(fingerprint).getBytes(StandardCharsets.UTF_8));
        if ("POST".equals(scene)) {
            AuditEntity queued = audits.queuePost(user, body, JSON.toJSONString(attachments), JSON.toJSONString(parameters), hash, submittedPost.id());
            posts.submit(submittedPost);
            return queued;
        }
        return audits.submitDraft(user, scene, body, JSON.toJSONString(attachments), JSON.toJSONString(parameters), hash);
    }

    @Override
    @Transactional
    public void review(String admin, String id, boolean approved, String reason) {
        admins.requireAdmin(admin);
        AuditEntity draft = audits.lock(id);
        if (!"PENDING".equals(draft.status())) throw BusinessException.invalid("该记录已处理，请刷新列表");
        if (reason != null && reason.length() > 200) throw BusinessException.invalid("审核原因最多200字");
        if (!approved && (reason == null || reason.isBlank())) throw BusinessException.invalid("请填写拒绝原因");
        String resource = "POST".equals(draft.scene()) && draft.resourceId() != null
                ? draft.resourceId() : approved ? publish(draft) : null;
        audits.recordDecision(id, approved ? "APPROVED" : "REJECTED", reason, resource);
        audits.rememberDecision(draft, approved ? "APPROVED" : "REJECTED", reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(AuditEntity result, String token, Instant now) {
        // 先以领取令牌争取结果写入权；同事务内发布失败会一并回滚。
        if (!audits.completeProcessing(result, token, now)) return;
        if ("APPROVED".equals(result.status()) && !"POST".equals(result.scene())) {
            audits.bindPublishedResource(result.id(), publish(result));
        }
    }

    private String publish(AuditEntity draft) {
        profileLocks.lockUsers(List.of(draft.authorId()));
        ProfileEntity author = profiles.lock(draft.authorId());
        if ("PROFILE".equals(draft.scene())) audits.requireCurrentProfileApproval(draft);
        // 帖子允许批准封禁前的投稿，旧版仅存稿件的路径也遵循此规则。
        if (!"POST".equals(draft.scene())) author.requireActive();
        List<String> images = JSON.parseArray(draft.imagesJson(), String.class);
        for (String image : images) media.requireOwner(image, draft.authorId());
        List<String> parameters = JSON.parseArray(draft.payload(), String.class);
        return switch (draft.scene()) {
            case "POST" -> posts.publish(draft.authorId(), parameters.get(0), draft.text(), images, parameters.get(1), parameters.get(2)).id();
            case "COMMENT" -> interactions.comment(parameters.get(3), draft.authorId(),
                    parameters.get(4).isEmpty() ? null : parameters.get(4), draft.text(), images).id();
            case "PROFILE" -> profiles.update(draft.authorId(), draft.text(), images.isEmpty() ? "" : images.get(0)).id();
            default -> throw BusinessException.invalid("审核场景无效");
        };
    }

    @Override
    public NumberedPageVO<AuditEntity> pending(String admin, String status, int page, int size) {
        admins.requireAdmin(admin);
        return audits.list(null, status, page, size);
    }

    private static String empty(String value) { return value == null ? "" : value; }
}
