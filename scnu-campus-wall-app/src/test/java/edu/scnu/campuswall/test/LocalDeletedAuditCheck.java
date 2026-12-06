package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.audit.IContentAuditCase;
import edu.scnu.campuswall.cases.community.IContentRemovalCase;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditProcessingRepository;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.commons.codec.digest.DigestUtils;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

/** 调用方统一回滚：撤回和注销后的旧审批、晚到的机器结果均不能复活内容。 */
final class LocalDeletedAuditCheck {
    private LocalDeletedAuditCheck() { }

    static void run(ConfigurableApplicationContext context, String admin, String category) {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        IContentAuditCase audits = context.getBean(IContentAuditCase.class);
        IAuditService records = context.getBean(IAuditService.class);
        IAuditProcessingRepository worker = context.getBean(IAuditProcessingRepository.class);
        IContentRemovalCase removal = context.getBean(IContentRemovalCase.class);
        IPostService posts = context.getBean(IPostService.class);
        for (boolean manual : List.of(false, true)) {
            String user = user(sql);
            AuditEntity draft = audits.submit(user, "POST", "撤回验证-" + UUID.randomUUID(), List.of(), category, "", "", null, null);
            if (manual) {
                Instant now = readyTime(context, draft.id());
                String token = UUID.randomUUID().toString();
                assertTrue(worker.claim(draft.id(), token, now, now.plusSeconds(300)));
                assertTrue(worker.complete(result(draft, "PENDING"), token, now));
            }
            removal.removePost(draft.resourceId(), user);
            if (manual) audits.review(admin, draft.id(), true, "");
            else {
                Instant now = readyTime(context, draft.id());
                String token = UUID.randomUUID().toString();
                if (worker.claim(draft.id(), token, now, now.plusSeconds(300))) {
                    worker.complete(result(draft, "APPROVED"), token, now);
                }
            }
            assertThrows(BusinessException.class, () -> posts.get(draft.resourceId()));
        }
        String source = user(sql);
        String post = posts.publish(source, category, "注销审批原帖-" + UUID.randomUUID(), List.of(), "", "").id();
        String commenter = user(sql);
        AuditEntity comment = audits.submit(commenter, "COMMENT", "注销待审评论", List.of(), "", "", "", post, null);
        pending(context, worker, comment);
        removal.removeUser(commenter);
        assertThrows(BusinessException.class, () -> audits.review(admin, comment.id(), true, ""));
        assertEquals(0, context.getBean(IInteractionService.class).status(post, source).comments());
        assertEquals(0, context.getBean(INotificationService.class).unreadCount(source, "comment"));
        String editor = user(sql);
        AuditEntity profile = audits.submit(editor, "PROFILE", "注销资料-" + UUID.randomUUID().toString().substring(0, 8),
                List.of(), "", "", "", "", "");
        pending(context, worker, profile);
        removal.removeUser(editor);
        assertThrows(BusinessException.class, () -> audits.review(admin, profile.id(), true, ""));
        assertThrows(BusinessException.class, () -> context.getBean(IProfileService.class).get(editor));
        String legacyAuthor = user(sql);
        AuditEntity deletedAuthorDraft = legacy(context, legacyAuthor, category, "PENDING");
        removal.removeUser(legacyAuthor);
        assertThrows(BusinessException.class, () -> audits.review(admin, deletedAuthorDraft.id(), true, ""));
        assertThrows(BusinessException.class, () -> posts.get(deletedAuthorDraft.id()));
        for (String state : List.of("WAITING", "PENDING", "PROCESSING")) {
            AuditEntity draft = legacy(context, source, category, "PROCESSING".equals(state) ? "WAITING" : state);
            String token = UUID.randomUUID().toString();
            Instant now = readyTime(context, draft.id());
            if ("PROCESSING".equals(state)) assertTrue(worker.claim(draft.id(), token, now, now.plusSeconds(300)));
            removal.removePost(draft.id(), source);
            if ("PROCESSING".equals(state)) assertFalse(worker.complete(result(draft, "APPROVED"), token, Instant.now()));
            assertFalse(worker.claim(draft.id(), "new-token", Instant.now(), Instant.now().plusSeconds(300)));
            assertThrows(BusinessException.class, () -> records.lock(draft.id()));
            assertThrows(BusinessException.class, () -> audits.review(admin, draft.id(), true, ""));
            assertThrows(BusinessException.class, () -> posts.get(draft.id()));
        }
        System.out.println("PASS：真实MySQL新版待审帖撤回后机器和人工晚到结果不复活；旧稿WAITING/PENDING/PROCESSING撤回后不再领取或审批；注销评论/资料/旧稿作者后不能批准；统一回滚");
    }

    private static String user(SqlSessionTemplate sql) {
        String user = "audit-delete-" + UUID.randomUUID();
        sql.insert("localAdminFixture.user", Map.of("id", user));
        return user;
    }

    private static void pending(ConfigurableApplicationContext context, IAuditProcessingRepository worker, AuditEntity draft) {
        Instant now = readyTime(context, draft.id());
        String token = UUID.randomUUID().toString();
        assertTrue(worker.claim(draft.id(), token, now, now.plusSeconds(300)),
                () -> "专用记录当前状态=" + context.getBean(IAuditRepository.class).lockById(draft.id()).status());
        assertTrue(worker.complete(result(draft, "PENDING"), token, now));
    }

    private static AuditEntity result(AuditEntity draft, String status) {
        return new AuditEntity(draft.id(), draft.scene(), draft.authorId(), draft.text(), draft.imagesJson(), draft.payload(),
                status, "", draft.resourceId(), draft.ruleVersion(), draft.contentHash(), draft.createTime(), Instant.now(),
                "APPROVED".equals(status) ? "ALIYUN" : null);
    }

    private static Instant readyTime(ConfigurableApplicationContext context, String id) {
        Instant due = context.getBean(SqlSessionTemplate.class).selectOne("localAdminFixture.getAuditNextAttemptTime", Map.of("id", id));
        assertNotNull(due);
        Instant now = Instant.now();
        // 测试推进到该专用任务的到期点，不依赖应用与数据库时钟的毫秒偏差。
        if (due.isAfter(now)) {
            System.out.println("专用领取测试时钟推进毫秒=" + java.time.Duration.between(now, due).toMillis());
            return due.plusMillis(1);
        }
        return now;
    }

    private static AuditEntity legacy(ConfigurableApplicationContext context, String user, String category, String status) {
        Instant now = Instant.now();
        AuditEntity draft = new AuditEntity(UUID.randomUUID().toString(), "POST", user, "撤回旧稿-" + UUID.randomUUID(), "[]",
                "[\"" + category + "\",\"\",\"\",\"\",\"\"]", status, "", null, 3,
                DigestUtils.sha256Hex(UUID.randomUUID().toString()), now, now);
        context.getBean(IAuditRepository.class).insert(draft);
        return draft;
    }
}
