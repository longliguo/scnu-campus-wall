package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.audit.IContentAuditCase;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.apache.commons.codec.digest.DigestUtils;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.Mockito;
import org.mockito.AdditionalAnswers;
import static org.junit.jupiter.api.Assertions.*;

/** 交错两个真实事务，验证等待新批准提交后不会继续使用旧的一致性快照。 */
final class LocalProfileSnapshotCheck {
    private LocalProfileSnapshotCheck() { }

    static void run(ConfigurableApplicationContext context, String admin) {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        IAuditRepository rows = context.getBean(IAuditRepository.class);
        IContentAuditCase audits = context.getBean(IContentAuditCase.class);
        IProfileService profiles = context.getBean(IProfileService.class);
        String user = "snapshot-check-" + UUID.randomUUID();
        String older = UUID.randomUUID().toString();
        String newer = UUID.randomUUID().toString();
        String olderHash = DigestUtils.sha256Hex(UUID.randomUUID().toString());
        String newerHash = DigestUtils.sha256Hex(UUID.randomUUID().toString());
        Map<String, String> fixture = Map.of("user", user, "older", older, "newer", newer,
                "olderHash", olderHash, "newerHash", newerHash);
        Instant now = Instant.now();
        TransactionTemplate fresh = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                sql.insert("localAdminFixture.user", Map.of("id", user));
                rows.insert(new AuditEntity(older, "PROFILE", user, "旧昵称", "[]", "[]", "PENDING", "", null, 3, olderHash, now, now));
                rows.insert(new AuditEntity(newer, "PROFILE", user, "新昵称", "[]", "[]", "PENDING", "", null, 3, newerHash, now.plusSeconds(1), now.plusSeconds(1)));
            });
            IContentAuditCase target = AopTestUtils.getUltimateTargetObject(audits);
            IAuditService original = (IAuditService) ReflectionTestUtils.getField(target, "audits");
            assertNotNull(original);
            IAuditService failing = Mockito.mock(IAuditService.class, AdditionalAnswers.delegatesTo(original));
            Mockito.doThrow(new IllegalStateException("测试结论写入失败")).when(failing)
                    .rememberDecision(Mockito.any(AuditEntity.class), Mockito.eq("APPROVED"), Mockito.eq(""));
            try {
                ReflectionTestUtils.setField(target, "audits", failing);
                IllegalStateException failure = assertThrows(IllegalStateException.class,
                        () -> audits.review(admin, newer, true, ""));
                assertEquals("测试结论写入失败", failure.getMessage());
            } finally {
                ReflectionTestUtils.setField(target, "audits", original);
            }
            assertEquals("管理端联调测试", profiles.get(user).nickname(), "正式资料必须回滚");
            assertEquals("PENDING", fresh.execute((org.springframework.transaction.TransactionStatus status) ->
                    rows.lockById(newer).status()), "审核状态必须回滚");
            System.out.println("PASS：真实MySQL资料更新及审核状态写入后结论保存异常，正式资料及审核状态全部回滚");
            TransactionTemplate banSnapshot = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            banSnapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
            banSnapshot.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                status.setRollbackOnly();
                context.getBean(IAdminAccountService.class).requireAdmin(admin);
                assertFalse(profiles.get(user).banned());
                fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus banStatus) ->
                        context.getBean(edu.scnu.campuswall.domain.profile.service.IProfileModerationService.class)
                                .setBanned(admin, user, true));
                edu.scnu.campuswall.types.exception.BusinessException failure = assertThrows(
                        edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> audits.review(admin, newer, true, ""));
                assertEquals(edu.scnu.campuswall.types.exception.BusinessException.Kind.FORBIDDEN, failure.kind());
                edu.scnu.campuswall.types.exception.BusinessException submission = assertThrows(
                        edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> audits.submit(user, "PROFILE", "禁止旧快照投稿", java.util.List.of(), "", "", "", "", ""));
                assertEquals(edu.scnu.campuswall.types.exception.BusinessException.Kind.FORBIDDEN, submission.kind());
            });
            assertEquals("管理端联调测试", profiles.get(user).nickname());
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) ->
                    context.getBean(edu.scnu.campuswall.domain.profile.service.IProfileModerationService.class)
                            .setBanned(admin, user, false));
            System.out.println("PASS：真实MySQL审核旧快照建立后另一事务封禁，资料审批仍拒绝且资料不变");
            TransactionTemplate olderTransaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            olderTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
            olderTransaction.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                status.setRollbackOnly();
                context.getBean(IAdminAccountService.class).requireAdmin(admin);
                assertEquals("管理端联调测试", profiles.get(user).nickname());
                fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus newerStatus) ->
                        audits.review(admin, newer, true, ""));
                assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> audits.review(admin, older, true, ""));
            });
            assertEquals("新昵称", profiles.get(user).nickname());
            assertEquals("PENDING", fresh.execute((org.springframework.transaction.TransactionStatus status) -> rows.lockById(older).status()));
        } finally {
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                sql.delete("localAdminFixture.removeProfileConclusions", fixture);
                sql.delete("localAdminFixture.removeProfileAudits", fixture);
                sql.delete("localAdminFixture.removeUser", fixture);
            });
        }
        System.out.println("PASS：真实MySQL旧事务快照建立后，新资料在独立事务批准，旧审批仍被拒绝；独立测试数据已清理");
    }
}
