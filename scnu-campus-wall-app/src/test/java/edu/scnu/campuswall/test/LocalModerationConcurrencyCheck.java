package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.post.service.ICategoryManagementService;
import edu.scnu.campuswall.domain.post.service.IFeedbackModerationService;
import edu.scnu.campuswall.domain.post.service.IFeedbackService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.service.IReportModerationService;
import edu.scnu.campuswall.domain.post.service.IReportService;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.domain.profile.service.IProfileModerationService;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IUserSessionDao;
import org.mockito.AdditionalAnswers;
import org.mockito.Mockito;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

/** 两个真实管理员竞争处理专用举报、反馈及同码分类，不覆盖先完成的结果。 */
final class LocalModerationConcurrencyCheck {
    private LocalModerationConcurrencyCheck() { }

    static void run(ConfigurableApplicationContext context, String admin, String user, String post,
            AtomicBoolean cleanupAllowed) throws Exception {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        String second = UUID.randomUUID().toString();
        String marker = "并发反馈-" + UUID.randomUUID();
        String code = "race_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        IReportModerationService reports = context.getBean(IReportModerationService.class);
        IFeedbackModerationService feedback = context.getBean(IFeedbackModerationService.class);
        ICategoryManagementService categories = context.getBean(ICategoryManagementService.class);
        Map<String, String> fixture = Map.of("post", post, "user", user, "content", marker);
        try {
            sql.insert("localAdminFixture.admin", Map.of("id", second, "hash",
                    context.getBean(PasswordEncoder.class).encode(UUID.randomUUID().toString())));
            assertTrue(context.getBean(IReportService.class).report(post, user, "其他", "并发处理测试", List.of()));
            context.getBean(IFeedbackService.class).feedback(user, marker);
            String reportId = sql.selectOne("localAdminFixture.getTestReportId", fixture);
            String feedbackId = sql.selectOne("localAdminFixture.getTestFeedbackId", fixture);
            assertNotNull(reportId);
            assertNotNull(feedbackId);
            boolean firstReportWon = race(() -> reports.process(admin, reportId, "accepted", "并发成立"),
                    () -> reports.process(second, reportId, "rejected", "并发驳回"), "举报不存在或已经处理", cleanupAllowed);
            assertEquals(firstReportWon ? admin : second,
                    sql.<String>selectOne("localAdminFixture.getTestReportAdmin", Map.of("id", reportId)));
            assertEquals(firstReportWon ? "accepted" : "rejected",
                    sql.<String>selectOne("localAdminFixture.getTestReportStatus", Map.of("id", reportId)));
            assertEquals(post, context.getBean(IPostService.class).get(post).id());
            boolean firstFeedbackWon = race(() -> feedback.process(admin, feedbackId, "并发处理一"),
                    () -> feedback.process(second, feedbackId, "并发处理二"), "反馈不存在或已经处理", cleanupAllowed);
            assertEquals(firstFeedbackWon ? admin : second,
                    sql.<String>selectOne("localAdminFixture.getTestFeedbackAdmin", Map.of("id", feedbackId)));
            assertEquals(firstFeedbackWon ? "并发处理一" : "并发处理二",
                    sql.<String>selectOne("localAdminFixture.getTestFeedbackRemark", Map.of("id", feedbackId)));
            boolean firstCategoryWon = race(() -> categories.create(admin, code, "并发分类一", 1, true),
                    () -> categories.create(second, code, "并发分类二", 2, false), "分类代码已存在", cleanupAllowed);
            assertEquals(firstCategoryWon ? "并发分类一" : "并发分类二",
                    sql.<String>selectOne("localAdminFixture.getTestCategoryLabel", Map.of("category", code)));
            checkConcurrentSessions(context, admin, user, cleanupAllowed);
        } finally {
            if (cleanupAllowed.get()) {
                sql.delete("localAdminFixture.removeTestReport", fixture);
                sql.delete("localAdminFixture.removeTestFeedback", fixture);
                sql.delete("localAdminFixture.removeCategory", Map.of("category", code));
                sql.delete("localAdminFixture.removeAdmin", Map.of("id", second));
            }
        }
        System.out.println("PASS：真实MySQL双管理员竞争处理举报、反馈及同码分类均恰好一方成功，处理人、结论和备注对应赢家；专用数据已清理");
    }

    private static void checkConcurrentSessions(ConfigurableApplicationContext context, String admin, String user,
            AtomicBoolean cleanupAllowed) throws Exception {
        IProfileRepository profiles = context.getBean(IProfileRepository.class);
        IProfileModerationService moderation = context.getBean(IProfileModerationService.class);
        String userId = context.getBean(IProfileDao.class).getUserIdByCode(user);
        assertNotNull(userId);
        try {
            String oldToken = profiles.createSession(user);
            AtomicReference<String> concurrentToken = new AtomicReference<String>();
            both(() -> moderation.setBanned(admin, user, true), () -> {
                try {
                    concurrentToken.set(profiles.createSession(user));
                } catch (BusinessException failure) {
                    assertEquals(BusinessException.Kind.FORBIDDEN, failure.kind());
                }
            }, cleanupAllowed);
            assertTrue(profiles.findSessionOwner(oldToken).isEmpty());
            if (concurrentToken.get() != null) assertTrue(profiles.findSessionOwner(concurrentToken.get()).isEmpty());
            assertEquals(BusinessException.Kind.FORBIDDEN,
                    assertThrows(BusinessException.class, () -> profiles.createSession(user)).kind());
            moderation.setBanned(admin, user, false);
            assertTrue(profiles.findSessionOwner(oldToken).isEmpty());
            String newToken = profiles.createSession(user);
            assertEquals(user, profiles.findSessionOwner(newToken).orElseThrow());
            both(() -> moderation.setBanned(admin, user, true), () -> moderation.setBanned(admin, user, false), cleanupAllowed);
            assertTrue(profiles.findSessionOwner(newToken).isEmpty(), "并发解封不能复活封禁清除的会话");
            moderation.setBanned(admin, user, false);
            String finalToken = profiles.createSession(user);
            assertEquals(user, profiles.findSessionOwner(finalToken).orElseThrow());
            IProfileRepository target = AopTestUtils.getUltimateTargetObject(profiles);
            IUserSessionDao original = (IUserSessionDao) ReflectionTestUtils.getField(target, "sessions");
            assertNotNull(original);
            IUserSessionDao failing = Mockito.mock(IUserSessionDao.class, AdditionalAnswers.delegatesTo(original));
            Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
                assertTrue(original.deleteSessionsByUserId(userId) > 0);
                throw new IllegalStateException("测试撤销会话后故障");
            }).when(failing).deleteSessionsByUserId(userId);
            try {
                ReflectionTestUtils.setField(target, "sessions", failing);
                IllegalStateException failure = assertThrows(IllegalStateException.class,
                        () -> moderation.setBanned(admin, user, true));
                assertEquals("测试撤销会话后故障", failure.getMessage());
            } finally {
                ReflectionTestUtils.setField(target, "sessions", original);
            }
            assertFalse(profiles.find(user).orElseThrow().banned());
            assertEquals(user, profiles.findSessionOwner(finalToken).orElseThrow(), "封禁失败必须恢复原有会话");
        } finally {
            if (cleanupAllowed.get()) {
                moderation.setBanned(admin, user, false);
                context.getBean(IUserSessionDao.class).deleteSessionsByUserId(userId);
            }
        }
        System.out.println("PASS：真实MySQL封禁与登录仓储发放会话并发、封禁解封并发，旧凭据均不复活；解封后可新建会话，专用会话已清理");
        System.out.println("PASS：真实MySQL封禁及删除会话后故障，封禁标志和原会话全部回滚");
    }

    private static void both(Runnable first, Runnable second, AtomicBoolean cleanupAllowed) throws Exception {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<Runnable>(2), new CustomizableThreadFactory("local-session-race-"),
                new ThreadPoolExecutor.AbortPolicy());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> firstResult = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                first.run();
                return true;
            });
            Future<Boolean> secondResult = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                second.run();
                return true;
            });
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            assertTrue(firstResult.get(30, TimeUnit.SECONDS));
            assertTrue(secondResult.get(30, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
            boolean terminated = executor.awaitTermination(60, TimeUnit.SECONDS);
            if (!terminated) cleanupAllowed.set(false);
            assertTrue(terminated, "会话并发线程必须全部退出");
        }
    }

    private static boolean race(Runnable first, Runnable second, String expectedError, AtomicBoolean cleanupAllowed)
            throws Exception {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<Runnable>(2), new CustomizableThreadFactory("local-moderation-race-"),
                new ThreadPoolExecutor.AbortPolicy());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> firstResult = executor.submit(() -> attempt(first, expectedError, ready, start));
            Future<Boolean> secondResult = executor.submit(() -> attempt(second, expectedError, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            boolean firstWon = firstResult.get(30, TimeUnit.SECONDS);
            boolean secondWon = secondResult.get(30, TimeUnit.SECONDS);
            assertTrue(firstWon != secondWon, "并发处理必须恰好一方成功");
            return firstWon;
        } finally {
            start.countDown();
            executor.shutdownNow();
            boolean terminated = executor.awaitTermination(60, TimeUnit.SECONDS);
            if (!terminated) cleanupAllowed.set(false);
            assertTrue(terminated, "并发线程必须全部退出");
        }
    }

    private static boolean attempt(Runnable action, String expectedError, CountDownLatch ready, CountDownLatch start)
            throws InterruptedException {
        ready.countDown();
        assertTrue(start.await(10, TimeUnit.SECONDS));
        try {
            action.run();
            return true;
        } catch (BusinessException failure) {
            assertEquals(BusinessException.Kind.INVALID, failure.kind());
            assertEquals(expectedError, failure.getMessage());
            return false;
        }
    }
}
