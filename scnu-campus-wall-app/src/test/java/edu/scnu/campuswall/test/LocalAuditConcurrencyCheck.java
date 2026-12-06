package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.audit.IContentAuditCase;
import edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.domain.profile.service.IProfileRemovalService;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import java.time.Instant;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.mockito.AdditionalAnswers;
import org.mockito.Mockito;
import org.apache.commons.codec.digest.DigestUtils;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

/** 使用独立提交的专用记录，验证两个管理员争抢同一待审记录。 */
final class LocalAuditConcurrencyCheck {
    private LocalAuditConcurrencyCheck() { }

    static void run(ConfigurableApplicationContext context, String admin) throws Exception {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        TransactionTemplate fresh = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        String secondAdmin = UUID.randomUUID().toString();
        String passwordHash = context.getBean(PasswordEncoder.class).encode(UUID.randomUUID().toString());
        try {
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) ->
                    sql.insert("localAdminFixture.admin", Map.of("id", secondAdmin, "hash", passwordHash)));
            check(context, fresh, admin, secondAdmin, true, true);
            check(context, fresh, admin, secondAdmin, false, false);
            check(context, fresh, admin, secondAdmin, true, false);
            checkDifferentDrafts(context, fresh, admin, secondAdmin);
        } finally {
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) ->
                    sql.delete("localAdminFixture.removeAdmin", Map.of("id", secondAdmin)));
        }
        System.out.println("PASS：真实MySQL双管理员三组并发审批均仅一方成功，最终状态及人工来源一致，专用数据已清理");
    }

    private static void checkDifferentDrafts(ConfigurableApplicationContext context, TransactionTemplate fresh,
            String firstAdmin, String secondAdmin) throws Exception {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        IAuditRepository rows = context.getBean(IAuditRepository.class);
        IContentAuditCase audits = context.getBean(IContentAuditCase.class);
        IContentAuditCase target = AopTestUtils.getUltimateTargetObject(audits);
        IProfileRemovalService original = (IProfileRemovalService) ReflectionTestUtils.getField(target, "profileLocks");
        assertNotNull(original);
        String user = "draft-race-check-" + UUID.randomUUID();
        String older = UUID.randomUUID().toString();
        String newer = UUID.randomUUID().toString();
        String olderHash = DigestUtils.sha256Hex(UUID.randomUUID().toString());
        String newerHash = DigestUtils.sha256Hex(UUID.randomUUID().toString());
        Map<String, String> fixture = Map.of("user", user, "older", older, "newer", newer,
                "olderHash", olderHash, "newerHash", newerHash);
        CountDownLatch newerAtUserLock = new CountDownLatch(1);
        CountDownLatch olderHasUserLock = new CountDownLatch(1);
        AtomicReference<Thread> olderThread = new AtomicReference<Thread>();
        IProfileRemovalService controlled = Mockito.mock(IProfileRemovalService.class, AdditionalAnswers.delegatesTo(original));
        Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
            List<String> users = invocation.getArgument(0);
            if (!users.equals(List.of(user))) {
                original.lockUsers(users);
            } else if (Thread.currentThread() == olderThread.get()) {
                assertTrue(newerAtUserLock.await(10, TimeUnit.SECONDS), "新稿件须已锁定审核记录");
                original.lockUsers(users);
                olderHasUserLock.countDown();
            } else {
                newerAtUserLock.countDown();
                assertTrue(olderHasUserLock.await(10, TimeUnit.SECONDS), "旧稿件须先获得用户锁");
                original.lockUsers(users);
            }
            return null;
        }).when(controlled).lockUsers(Mockito.<List<String>>any());
        ThreadPoolExecutor executor = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<Runnable>(2), new CustomizableThreadFactory("local-profile-race-"),
                new ThreadPoolExecutor.AbortPolicy());
        boolean terminated = false;
        try {
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                sql.insert("localAdminFixture.user", Map.of("id", user));
                Instant now = Instant.now();
                rows.insert(new AuditEntity(older, "PROFILE", user, "并发旧昵称", "[]", "[]", "PENDING",
                        "", null, 3, olderHash, now, now));
                rows.insert(new AuditEntity(newer, "PROFILE", user, "并发新昵称", "[]", "[]", "PENDING",
                        "", null, 3, newerHash, now.plusSeconds(1), now.plusSeconds(1)));
            });
            ReflectionTestUtils.setField(target, "profileLocks", controlled);
            Future<Boolean> olderResult = executor.submit(() -> {
                olderThread.set(Thread.currentThread());
                audits.review(firstAdmin, older, true, "");
                return true;
            });
            Future<Boolean> newerResult = executor.submit(() -> {
                audits.review(secondAdmin, newer, true, "");
                return true;
            });
            assertTrue(olderResult.get(30, TimeUnit.SECONDS));
            assertTrue(newerResult.get(30, TimeUnit.SECONDS));
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                assertEquals("APPROVED", rows.lockById(older).status());
                assertEquals("APPROVED", rows.lockById(newer).status());
                assertEquals("并发新昵称", context.getBean(IProfileService.class).get(user).nickname());
            });
        } finally {
            executor.shutdownNow();
            try {
                terminated = executor.awaitTermination(60, TimeUnit.SECONDS);
            } finally {
                ReflectionTestUtils.setField(target, "profileLocks", original);
            }
            if (terminated) {
                fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                    sql.delete("localAdminFixture.removeProfileConclusions", fixture);
                    sql.delete("localAdminFixture.removeProfileAudits", fixture);
                    sql.delete("localAdminFixture.removeUser", fixture);
                });
            }
        }
        assertTrue(terminated, "不同稿件审批线程须全部退出");
        System.out.println("PASS：真实MySQL同作者不同稿件交错批准无SQL异常，最终保留新昵称，专用数据已清理");
    }

    private static void check(ConfigurableApplicationContext context, TransactionTemplate fresh,
            String firstAdmin, String secondAdmin, boolean firstDecision, boolean secondDecision) throws Exception {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        IAuditRepository rows = context.getBean(IAuditRepository.class);
        IContentAuditCase audits = context.getBean(IContentAuditCase.class);
        String user = "concurrency-check-" + UUID.randomUUID();
        String id = UUID.randomUUID().toString();
        String hash = DigestUtils.sha256Hex(UUID.randomUUID().toString());
        Map<String, String> fixture = Map.of("user", user, "older", id, "newer", id,
                "olderHash", hash, "newerHash", hash);
        ThreadPoolExecutor executor = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<Runnable>(2), new CustomizableThreadFactory("local-audit-check-"),
                new ThreadPoolExecutor.AbortPolicy());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        boolean terminated = false;
        try {
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                sql.insert("localAdminFixture.user", Map.of("id", user));
                Instant now = Instant.now();
                rows.insert(new AuditEntity(id, "PROFILE", user, "并发审核昵称", "[]", "[]", "PENDING",
                        "", null, 3, hash, now, now));
            });
            Future<Boolean> first = executor.submit(() -> review(audits, firstAdmin, id, firstDecision, ready, start));
            Future<Boolean> second = executor.submit(() -> review(audits, secondAdmin, id, secondDecision, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS), "两名管理员须均准备完毕");
            start.countDown();
            boolean firstWon = first.get(30, TimeUnit.SECONDS);
            boolean secondWon = second.get(30, TimeUnit.SECONDS);
            assertTrue(firstWon != secondWon, "同一记录必须恰好一个审批成功");
            AuditEntity result = fresh.execute((org.springframework.transaction.TransactionStatus status) -> rows.lockById(id));
            assertNotNull(result);
            boolean approved = firstWon ? firstDecision : secondDecision;
            assertEquals(approved ? "APPROVED" : "REJECTED", result.status());
            assertEquals("MANUAL", result.source());
        } finally {
            start.countDown();
            executor.shutdownNow();
            terminated = executor.awaitTermination(60, TimeUnit.SECONDS);
            // 只有工作线程停止后才能清理，避免审批与删除测试记录交错。
            if (terminated) {
                fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                    sql.delete("localAdminFixture.removeProfileConclusions", fixture);
                    sql.delete("localAdminFixture.removeProfileAudits", fixture);
                    sql.delete("localAdminFixture.removeUser", fixture);
                });
            }
        }
        assertTrue(terminated, "并发审批线程须全部退出");
    }

    private static boolean review(IContentAuditCase audits, String admin, String id, boolean approved,
            CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        assertTrue(start.await(10, TimeUnit.SECONDS), "并发审批须同步起跑");
        try {
            audits.review(admin, id, approved, approved ? "" : "并发测试拒绝");
            return true;
        } catch (BusinessException failure) {
            if (!"该记录已处理，请刷新列表".equals(failure.getMessage())) {
                throw failure;
            }
            return false;
        }
    }
}
