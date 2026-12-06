package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.community.IAdminContentRemovalCase;
import edu.scnu.campuswall.cases.community.IInteractionCase;
import edu.scnu.campuswall.domain.notification.service.INotificationRemovalService;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.mybatis.spring.SqlSessionTemplate;
import org.mockito.AdditionalAnswers;
import org.mockito.Mockito;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.scheduling.concurrent.CustomizableThreadFactory;
import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.cases.audit.IContentAuditCase;
import edu.scnu.campuswall.cases.community.IReportCase;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.infrastructure.dao.IAuditDao;
import java.time.Instant;
import edu.scnu.campuswall.domain.profile.adapter.repository.IProfileRepository;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IUserSessionDao;
import edu.scnu.campuswall.test.support.AdminBrowserRunner;
import static org.junit.jupiter.api.Assertions.*;

/** 对已提交的专用数据注入末段故障，检查真实数据库的删除事务回滚。 */
final class LocalRemovalRollbackCheck {
    private LocalRemovalRollbackCheck() { }

    static void run(ConfigurableApplicationContext context, String admin, String adminPassword) throws Exception {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        TransactionTemplate fresh = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        String owner = "remove-owner-" + UUID.randomUUID();
        String visitor = "remove-visitor-" + UUID.randomUUID();
        String pendingAuthor = "remove-pending-" + UUID.randomUUID();
        String category = "check_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String browserAdmin = UUID.randomUUID().toString();
        String browserPassword = UUID.randomUUID().toString();
        IPostService posts = context.getBean(IPostService.class);
        IInteractionCase interactions = context.getBean(IInteractionCase.class);
        IInteractionService comments = context.getBean(IInteractionService.class);
        INotificationService notifications = context.getBean(INotificationService.class);
        IAdminContentRemovalCase removal = context.getBean(IAdminContentRemovalCase.class);
        IAdminContentRemovalCase target = AopTestUtils.getUltimateTargetObject(removal);
        IInteractionCase interactionTarget = AopTestUtils.getUltimateTargetObject(interactions);
        INotificationRemovalService original = (INotificationRemovalService) ReflectionTestUtils.getField(target, "notifications");
        assertNotNull(original);
        IInteractionService originalInteractions = (IInteractionService) ReflectionTestUtils.getField(interactionTarget, "interactions");
        assertNotNull(originalInteractions);
        Map<String, String> cleanupPosts = new LinkedHashMap<String, String>();
        AtomicReference<AuditEntity> pendingAudit = new AtomicReference<AuditEntity>();
        AtomicBoolean cleanupAllowed = new AtomicBoolean(true);
        try (LocalBusinessSearchCheck search = new LocalBusinessSearchCheck(context)) {
            Data data = fresh.execute((org.springframework.transaction.TransactionStatus status) -> {
                sql.insert("localAdminFixture.user", Map.of("id", owner));
                sql.insert("localAdminFixture.user", Map.of("id", visitor));
                sql.insert("localAdminFixture.user", Map.of("id", pendingAuthor));
                sql.insert("localAdminFixture.category", Map.of("id", category));
                sql.insert("localAdminFixture.admin", Map.of("id", browserAdmin, "hash", context.getBean(
                        org.springframework.security.crypto.password.PasswordEncoder.class).encode(browserPassword)));
                IContentAuditCase audits = context.getBean(IContentAuditCase.class);
                AuditEntity draft = pendingPost(context, owner, category, "删除事务回滚联调");
                audits.review(admin, draft.id(), true, "");
                String post = draft.resourceId();
                cleanupPosts.put(post, owner);
                CommentEntity root = interactions.comment(post, visitor, null, "根评论", List.of());
                CommentEntity reply = interactions.comment(post, owner, root.id(), "回复", List.of());
                interactions.like(post, visitor, true);
                interactions.favorite(post, visitor, true);
                interactions.likeComment(post, root.id(), owner, true);
                return new Data(post, root.id(), reply.id());
            });
            assertNotNull(data);
            search.sync(data.post(), true);
            LocalModerationConcurrencyCheck.run(context, admin, visitor, data.post(), cleanupAllowed);
            InteractionVO initial = comments.status(data.post(), visitor);
            assertEquals(2, initial.comments());
            assertEquals(1, initial.likes());
            assertTrue(initial.favorited());
            CommentReactionVO reaction = comments.commentReaction(data.root(), owner);
            List<Long> unread = unreadCounts(notifications, owner, visitor);
            assertTrue(unread.stream().mapToLong(Long::longValue).sum() > 0);
            Long tasks = sql.selectOne("localAdminFixture.countPostTasks", Map.of("post", data.post()));
            INotificationRemovalService failing = Mockito.mock(INotificationRemovalService.class, AdditionalAnswers.delegatesTo(original));
            Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
                original.removeDeletedContent(data.post());
                throw new IllegalStateException("测试通知清理后故障");
            }).when(failing).removeDeletedContent(data.post());
            ReflectionTestUtils.setField(target, "notifications", failing);
            for (boolean wholePost : List.of(false, true)) {
                IllegalStateException failure = assertThrows(IllegalStateException.class, () -> {
                    if (wholePost) removal.removePost(admin, data.post());
                    else removal.removeComment(admin, data.post(), data.root());
                });
                assertEquals("测试通知清理后故障", failure.getMessage());
                fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                    assertEquals(data.post(), posts.get(data.post()).id());
                    assertEquals(initial, comments.status(data.post(), visitor));
                    assertEquals(2, comments.findComments(List.of(data.root(), data.reply())).size());
                    assertEquals(reaction, comments.commentReaction(data.root(), owner));
                    assertEquals(unread, unreadCounts(notifications, owner, visitor));
                    Long actualTasks = sql.selectOne("localAdminFixture.countPostTasks", Map.of("post", data.post()));
                    assertEquals(tasks, actualTasks);
                });
            }
            ReflectionTestUtils.setField(target, "notifications", original);
            AtomicReference<String> racingReply = new AtomicReference<String>();
            CountDownLatch targetRead = new CountDownLatch(1);
            CountDownLatch targetDeleted = new CountDownLatch(1);
            IInteractionService controlled = Mockito.mock(IInteractionService.class, AdditionalAnswers.delegatesTo(originalInteractions));
            Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
                CommentEntity beforeDeletion = originalInteractions.requireReplyTarget(data.post(), data.root());
                targetRead.countDown();
                assertTrue(targetDeleted.await(10, TimeUnit.SECONDS));
                return beforeDeletion;
            }).when(controlled).requireReplyTarget(data.post(), data.root());
            ReflectionTestUtils.setField(interactionTarget, "interactions", controlled);
            race(() -> {
                try {
                    assertTrue(targetRead.await(10, TimeUnit.SECONDS));
                    removal.removeComment(admin, data.post(), data.root());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                } finally {
                    targetDeleted.countDown();
                }
            },
                    () -> racingReply.set(interactions.comment(data.post(), owner, data.root(), "并发回复", List.of()).id()),
                    cleanupAllowed);
            ReflectionTestUtils.setField(interactionTarget, "interactions", originalInteractions);
            assertTrue(comments.findComments(List.of(data.root(), data.reply())).isEmpty());
            if (racingReply.get() != null) assertTrue(comments.findComments(List.of(racingReply.get())).isEmpty());
            assertEquals(0, comments.status(data.post(), visitor).comments());
            CommentEntity likeTarget = fresh.execute((org.springframework.transaction.TransactionStatus status) ->
                    interactions.comment(data.post(), visitor, null, "并发点赞目标", List.of()));
            assertNotNull(likeTarget);
            CountDownLatch likeTargetRead = new CountDownLatch(1);
            CountDownLatch likeTargetDeleted = new CountDownLatch(1);
            IInteractionService controlledLikes = Mockito.mock(IInteractionService.class, AdditionalAnswers.delegatesTo(originalInteractions));
            Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
                CommentEntity beforeDeletion = originalInteractions.requireComment(data.post(), likeTarget.id());
                likeTargetRead.countDown();
                assertTrue(likeTargetDeleted.await(10, TimeUnit.SECONDS));
                return beforeDeletion;
            }).when(controlledLikes).requireComment(data.post(), likeTarget.id());
            ReflectionTestUtils.setField(interactionTarget, "interactions", controlledLikes);
            race(() -> {
                try {
                    assertTrue(likeTargetRead.await(10, TimeUnit.SECONDS));
                    removal.removeComment(admin, data.post(), likeTarget.id());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                } finally {
                    likeTargetDeleted.countDown();
                }
            }, () -> interactions.likeComment(data.post(), likeTarget.id(), owner, true), cleanupAllowed);
            ReflectionTestUtils.setField(interactionTarget, "interactions", originalInteractions);
            assertEquals(new CommentReactionVO(0, false), comments.commentReaction(likeTarget.id(), owner));
            PendingReply pending = fresh.execute((org.springframework.transaction.TransactionStatus status) -> {
                CommentEntity replyTarget = interactions.comment(data.post(), visitor, null, "待审回复的目标", List.of());
                AuditEntity draft = context.getBean(IContentAuditCase.class).submit(pendingAuthor, "COMMENT", "并发待审回复",
                        List.of(), "", "", "", data.post(), replyTarget.id());
                pendingAudit.set(draft);
                makePending(context, draft);
                return new PendingReply(replyTarget.id(), draft);
            });
            assertNotNull(pending);
            CountDownLatch approvalTargetRead = new CountDownLatch(1);
            CountDownLatch approvalTargetDeleted = new CountDownLatch(1);
            IInteractionService controlledApproval = Mockito.mock(IInteractionService.class, AdditionalAnswers.delegatesTo(originalInteractions));
            Mockito.doAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
                CommentEntity beforeDeletion = originalInteractions.requireReplyTarget(data.post(), pending.target());
                approvalTargetRead.countDown();
                assertTrue(approvalTargetDeleted.await(10, TimeUnit.SECONDS));
                return beforeDeletion;
            }).when(controlledApproval).requireReplyTarget(data.post(), pending.target());
            ReflectionTestUtils.setField(interactionTarget, "interactions", controlledApproval);
            race(() -> {
                try {
                    assertTrue(approvalTargetRead.await(10, TimeUnit.SECONDS));
                    removal.removeComment(admin, data.post(), pending.target());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                } finally {
                    approvalTargetDeleted.countDown();
                }
            }, () -> context.getBean(IContentAuditCase.class).review(admin, pending.draft().id(), true, ""), cleanupAllowed);
            ReflectionTestUtils.setField(interactionTarget, "interactions", originalInteractions);
            fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                AuditEntity result = context.getBean(IAuditService.class).lock(pending.draft().id());
                assertEquals("PENDING", result.status());
                assertNull(result.resourceId());
                assertEquals(0, comments.status(data.post(), visitor).comments());
                assertEquals(0, notifications.unreadCount(visitor, "comment"));
            });
            race(() -> removal.removePost(admin, data.post()), () -> fresh.executeWithoutResult(
                    (org.springframework.transaction.TransactionStatus status) -> {
                        interactions.like(data.post(), owner, true);
                        interactions.favorite(data.post(), owner, true);
                        interactions.comment(data.post(), owner, null, "并发新评论", List.of());
                        assertTrue(context.getBean(IReportCase.class).report(data.post(), visitor, "其他", "并发举报", List.of()));
                    }), cleanupAllowed);
            assertThrows(BusinessException.class, () -> posts.get(data.post()));
            assertTrue(comments.findComments(List.of(data.root(), data.reply())).isEmpty());
            assertTrue(posts.favorites(owner, 1, 20, null).items().isEmpty());
            assertTrue(posts.favorites(visitor, 1, 20, null).items().isEmpty());
            assertEquals(List.of(0L, 0L, 0L, 0L), unreadCounts(notifications, owner, visitor));
            assertEquals(0L, sql.<Long>selectOne("localAdminFixture.countVisibleReportsByPost", Map.of("post", data.post())));
            search.sync(data.post(), false);
            String marker = "浏览器审批联调-" + UUID.randomUUID();
            AuditEntity browserDraft = fresh.execute((org.springframework.transaction.TransactionStatus status) ->
                    pendingPost(context, visitor, category, marker));
            assertNotNull(browserDraft);
            cleanupPosts.put(browserDraft.resourceId(), visitor);
            String userToken = context.getBean(IProfileRepository.class).createSession(visitor);
            int apiPort = ((org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext) context)
                    .getWebServer().getPort();
            AdminBrowserRunner.run(apiPort, admin, adminPassword, List.of("test/real-read.browser.mjs"),
                    Map.of("ADMIN_TEST_POST_ID", browserDraft.resourceId(), "ADMIN_TEST_POST_MARKER", marker,
                            "ADMIN_TEST_USER_TOKEN", userToken, "ADMIN_TEST_SECOND_USERNAME", browserAdmin,
                            "ADMIN_TEST_SECOND_PASSWORD", browserPassword));
            assertThrows(BusinessException.class, () -> posts.get(browserDraft.resourceId()));
        } finally {
            ReflectionTestUtils.setField(target, "notifications", original);
            ReflectionTestUtils.setField(interactionTarget, "interactions", originalInteractions);
            if (cleanupAllowed.get()) fresh.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                for (Map.Entry<String, String> post : cleanupPosts.entrySet()) {
                    Map<String, String> fixture = Map.of("post", post.getKey(), "user", post.getValue());
                    sql.delete("localAdminFixture.removeTestReport", Map.of("post", post.getKey(), "user", visitor));
                    for (String statement : List.of("removePostNotifications", "removePostCommentLikes", "removePostLikes",
                            "removePostFavorites", "removePostComments", "removePostTasks", "removePostConclusions", "removePostAudits", "removePost")) {
                        sql.delete("localAdminFixture." + statement, fixture);
                    }
                }
                if (pendingAudit.get() != null) {
                    AuditEntity draft = pendingAudit.get();
                    sql.delete("localAdminFixture.removeExactAuditConclusion",
                            Map.of("scene", draft.scene(), "hash", draft.contentHash(), "version", draft.ruleVersion()));
                    sql.delete("localAdminFixture.removeExactAudit", Map.of("id", draft.id(), "user", pendingAuthor));
                }
                sql.delete("localAdminFixture.removeCategory", Map.of("category", category));
                sql.delete("localAdminFixture.removeAdmin", Map.of("id", browserAdmin));
                for (String user : List.of(visitor, owner, pendingAuthor)) {
                    String userId = context.getBean(IProfileDao.class).getUserIdByCode(user);
                    if (userId != null) context.getBean(IUserSessionDao.class).deleteSessionsByUserId(userId);
                }
                sql.delete("localAdminFixture.removeUser", Map.of("user", visitor));
                sql.delete("localAdminFixture.removeUser", Map.of("user", owner));
                sql.delete("localAdminFixture.removeUser", Map.of("user", pendingAuthor));
            });
        }
        System.out.println("PASS：真实MySQL删评论和删帖末段故障，正文、回复树、点赞收藏、通知及搜索任务全部回滚；专用数据已清理");
        System.out.println("PASS：真实MySQL删评论与新回复、删帖与点赞收藏评论并发，最终无可见孤立内容或失效收藏通知");
        System.out.println("PASS：真实MySQL删评论与待审回复批准固定交错，审批失败保留PENDING且无正式数据或通知；删帖与举报竞争后举报不可见");
        System.out.println("PASS：真实投稿批准、MySQL同步任务、正式投影与同步服务、ES可检索；删除后任务同步至ES不可检索；独立索引已清理");
    }

    private static List<Long> unreadCounts(INotificationService notifications, String owner, String visitor) {
        return List.of(notifications.unreadCount(owner, "like"), notifications.unreadCount(owner, "comment"),
                notifications.unreadCount(visitor, "like"), notifications.unreadCount(visitor, "comment"));
    }

    private record Data(String post, String root, String reply) { }
    private record PendingReply(String target, AuditEntity draft) { }

    private static AuditEntity pendingPost(ConfigurableApplicationContext context, String user, String category, String text) {
        AuditEntity draft = context.getBean(IContentAuditCase.class).submit(user, "POST", text, List.of(), category, "", "", null, null);
        makePending(context, draft);
        return draft;
    }

    private static void makePending(ConfigurableApplicationContext context, AuditEntity draft) {
        IAuditDao rows = context.getBean(IAuditDao.class);
        String claim = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Instant due = context.getBean(SqlSessionTemplate.class).selectOne("localAdminFixture.getAuditNextAttemptTime", Map.of("id", draft.id()));
        assertNotNull(due);
        if (due.isAfter(now)) now = due.plusMillis(1);
        assertEquals(1, rows.updateAuditClaim(draft.id(), claim, now, now.plusSeconds(300)));
        assertEquals(1, rows.updateAuditProcessingResult(draft.id(), claim, "PENDING", "", null, now));
    }

    private static void race(Runnable deletion, Runnable interaction, AtomicBoolean cleanupAllowed) throws Exception {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<Runnable>(2), new CustomizableThreadFactory("local-removal-race-"),
                new ThreadPoolExecutor.AbortPolicy());
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> deleting = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                deletion.run();
                return true;
            });
            Future<Boolean> interacting = executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                try {
                    interaction.run();
                    return true;
                } catch (BusinessException failure) {
                    assertTrue(failure.kind() == BusinessException.Kind.MISSING
                            || failure.kind() == BusinessException.Kind.INVALID && "回复目标不属于当前帖子".equals(failure.getMessage()),
                            "删除先完成时仅允许资源不存在或目标已失效");
                    return false;
                }
            });
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            assertTrue(deleting.get(30, TimeUnit.SECONDS));
            interacting.get(30, TimeUnit.SECONDS);
        } finally {
            start.countDown();
            executor.shutdownNow();
            boolean terminated = executor.awaitTermination(60, TimeUnit.SECONDS);
            if (!terminated) cleanupAllowed.set(false);
            assertTrue(terminated, "并发线程必须停止后才清理专用数据");
        }
    }
}
