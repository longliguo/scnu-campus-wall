package edu.scnu.campuswall.test;

import edu.scnu.campuswall.Application;
import edu.scnu.campuswall.cases.audit.IContentAuditCase;
import edu.scnu.campuswall.domain.audit.model.entity.AuditEntity;
import edu.scnu.campuswall.domain.audit.service.IAuditService;
import edu.scnu.campuswall.domain.post.service.IContentModerationService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.profile.service.IProfileModerationService;
import edu.scnu.campuswall.infrastructure.dao.IAuditDao;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** 显式运行的本机联调检查；专用数据回滚或定向清理，不扫描或处理既有待审内容。 */
public final class LocalAdminCheck {
    private LocalAdminCheck() { }

    public static void main(String[] args) throws Exception {
        if (!"true".equals(System.getenv("RUN_LOCAL_ADMIN_CHECK"))) {
            throw new IllegalStateException("须显式授权本机联调");
        }
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Application.class)
                .initializers((org.springframework.context.ConfigurableApplicationContext application) ->
                        application.addBeanFactoryPostProcessor((org.springframework.beans.factory.config.ConfigurableListableBeanFactory factory) -> {
                            BeanDefinitionRegistry registry = (BeanDefinitionRegistry) factory;
                            String scheduler = "org.springframework.context.annotation.internalScheduledAnnotationProcessor";
                            if (registry.containsBeanDefinition(scheduler)) registry.removeBeanDefinition(scheduler);
                        }))
                .run("--server.port=0", "--server.address=127.0.0.1", "--logging.level.root=ERROR",
                        "--logging.level.edu.scnu.campuswall.infrastructure.dao=OFF",
                        "--campus.audit.qwen.api-key=", "--campus.audit.aliyun.access-key-id=",
                        "--campus.audit.aliyun.access-key-secret=")) {
            SqlSessionFactory factory = context.getBean(SqlSessionFactory.class);
            assertInstanceOf(edu.scnu.campuswall.infrastructure.adapter.repository.MysqlAuditRepository.class,
                    context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository.class));
            int port = ((org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext) context)
                    .getWebServer().getPort();
            HttpClient client = HttpClient.newHttpClient();
            for (String path : List.of("posts/pages", "comments/pages", "audits/pages", "reports/pages",
                    "users/pages", "feedback/pages", "categories", "audits/settings", "me")) {
                HttpResponse<String> response = client.send(HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + "/api/admin/v1/" + path)).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                assertEquals(401, response.statusCode(), "匿名读取必须被拒绝：" + path);
            }
            HttpResponse<String> rejectedWrite = client.send(HttpRequest.newBuilder(
                    URI.create("http://127.0.0.1:" + port + "/api/admin/v1/posts/nonexistent"))
                    .DELETE().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(403, rejectedWrite.statusCode(), "无CSRF删除必须被拒绝");
            try (InputStream input = LocalAdminCheck.class.getResourceAsStream("/local-admin-fixture.xml")) {
                assertNotNull(input);
                new XMLMapperBuilder(input, factory.getConfiguration(), "local-admin-fixture.xml",
                        factory.getConfiguration().getSqlFragments()).parse();
            }
            checkHttpAuthentication(context, port);
            LocalStorageCheck.search(context);
            LocalStorageCheck.images(context);
            TransactionTemplate transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            transaction.executeWithoutResult((org.springframework.transaction.TransactionStatus status) -> {
                status.setRollbackOnly();
                SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
                String admin = UUID.randomUUID().toString();
                String user = "admin-check-" + UUID.randomUUID();
                String category = "check_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
                String hash = context.getBean(PasswordEncoder.class).encode(UUID.randomUUID().toString());
                sql.insert("localAdminFixture.admin", Map.of("id", admin, "hash", hash));
                sql.insert("localAdminFixture.user", Map.of("id", user));
                sql.insert("localAdminFixture.category", Map.of("id", category));
                IContentModerationService moderation = context.getBean(IContentModerationService.class);
                assertEquals(0, moderation.listPostsPage(admin, user, 20, 1).total());
                IContentAuditCase audits = context.getBean(IContentAuditCase.class);
                AuditEntity draft = audits.submit(user, "POST", "管理端封禁后批准联调 " + UUID.randomUUID(),
                        List.of(), category, "", "", null, null);
                IAuditDao rows = context.getBean(IAuditDao.class);
                String claim = UUID.randomUUID().toString();
                Instant now = Instant.now();
                assertEquals(1, rows.updateAuditClaim(draft.id(), claim, now, now.plusSeconds(300)));
                assertEquals(1, rows.updateAuditProcessingResult(draft.id(), claim, "PENDING", "", null, now));
                edu.scnu.campuswall.infrastructure.dao.IUserSessionDao sessions =
                        context.getBean(edu.scnu.campuswall.infrastructure.dao.IUserSessionDao.class);
                String internalUser = context.getBean(edu.scnu.campuswall.infrastructure.dao.IProfileDao.class).getUserIdByCode(user);
                byte[] firstCredential = org.apache.commons.codec.digest.DigestUtils.sha256(UUID.randomUUID().toString());
                byte[] secondCredential = org.apache.commons.codec.digest.DigestUtils.sha256(UUID.randomUUID().toString());
                assertEquals(1, sessions.insertSession(internalUser, firstCredential));
                assertEquals(1, sessions.insertSession(internalUser, secondCredential));
                assertEquals(user, sessions.getSessionOwnerByTokenHash(firstCredential));
                assertEquals(user, sessions.getSessionOwnerByTokenHash(secondCredential));
                context.getBean(IProfileModerationService.class).setBanned(admin, user, true);
                assertNull(sessions.getSessionOwnerByTokenHash(firstCredential));
                assertNull(sessions.getSessionOwnerByTokenHash(secondCredential));
                assertEquals(1, context.getBean(IContentModerationService.class).listPostsPage(admin, user, 20, 1).total());
                assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> context.getBean(IPostService.class).get(draft.resourceId()));
                audits.review(admin, draft.id(), true, "");
                assertEquals("APPROVED", context.getBean(IAuditService.class).lock(draft.id()).status());
                assertEquals(draft.resourceId(), context.getBean(IPostService.class).get(draft.resourceId()).id());
                assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> audits.review(admin, draft.id(), false, "重复处理"));
                context.getBean(IProfileModerationService.class).setBanned(admin, user, false);
                assertNull(sessions.getSessionOwnerByTokenHash(firstCredential));
                assertNull(sessions.getSessionOwnerByTokenHash(secondCredential));
                byte[] newCredential = org.apache.commons.codec.digest.DigestUtils.sha256(UUID.randomUUID().toString());
                assertEquals(1, sessions.insertSession(internalUser, newCredential));
                assertEquals(user, sessions.getSessionOwnerByTokenHash(newCredential));
                System.out.println("PASS：真实MySQL封禁清除多份会话、解封不恢复旧凭据、新会话可用");
                for (int count = 1; count <= 41; count++) {
                    if (count > 1) context.getBean(IPostService.class).publish(user, category,
                            "分页联调帖子 " + count, List.of(), "", "");
                    if (List.of(1, 19, 20, 21, 40, 41).contains(count)) {
                        int pages = (count + 19) / 20;
                        java.util.Set<String> seen = new java.util.HashSet<String>();
                        for (int page = 1; page <= pages; page++) {
                            edu.scnu.campuswall.types.paging.NumberedPageVO<edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity> result =
                                    moderation.listPostsPage(admin, user, 20, page);
                            assertEquals(count, result.total());
                            assertEquals(Math.min(20, count - (page - 1) * 20), result.items().size());
                            for (edu.scnu.campuswall.domain.post.model.entity.ModerationContentEntity item : result.items()) {
                                assertTrue(seen.add(item.id()), "跨页记录不得重复");
                            }
                        }
                        assertEquals(count, seen.size());
                        assertTrue(moderation.listPostsPage(admin, user, 20, pages + 1).items().isEmpty());
                    }
                }
                assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> moderation.listPostsPage(admin, user, 20, 0));
                assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> moderation.listPostsPage(admin, user, 101, 1));
                String scaleKeyword = "规模联调-" + UUID.randomUUID();
                for (int count = 42; count <= 1001; count++) {
                    context.getBean(IPostService.class).publish(user, category,
                            scaleKeyword + " " + count, List.of(), "", "");
                }
                long queryStarted = System.nanoTime();
                assertEquals(20, moderation.listPostsPage(admin, user, 20, 1).items().size());
                assertEquals(1, moderation.listPostsPage(admin, user, 20, 51).items().size());
                assertEquals(1001, moderation.listPostsPage(admin, user, 20, 51).total());
                assertEquals(960, moderation.listPostsPage(admin, scaleKeyword, 20, 1).total());
                for (String keyword : List.of("中文😀" + UUID.randomUUID(), "' OR '1'='1", "百分号%_" + UUID.randomUUID())) {
                    assertEquals(0, moderation.listPostsPage(admin, keyword, 20, 1).total());
                    assertEquals(0, moderation.listCommentsPage(admin, keyword, null, 20, 1).total());
                    assertEquals(0, context.getBean(IProfileModerationService.class)
                            .listUsersPage(admin, keyword, 20, 1).total());
                }
                System.out.println("PASS：真实MySQL专用1001条帖子首屏、深分页和关键词筛选，4次分页调用耗时毫秒="
                        + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - queryStarted));
                String legacyAuthor = "legacy-check-" + UUID.randomUUID();
                sql.insert("localAdminFixture.user", Map.of("id", legacyAuthor));
                AuditEntity legacy = new AuditEntity(UUID.randomUUID().toString(), "POST", legacyAuthor,
                        "旧版待审帖子", "[]", "[\"" + category + "\",\"\",\"\",\"\",\"\"]",
                        "PENDING", "", null, 3, UUID.randomUUID().toString(), now, now);
                context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository.class).insert(legacy);
                context.getBean(IProfileModerationService.class).setBanned(admin, legacyAuthor, true);
                audits.review(admin, legacy.id(), true, "");
                String published = context.getBean(IAuditService.class).lock(legacy.id()).resourceId();
                assertNotNull(published);
                assertEquals(legacyAuthor, context.getBean(IPostService.class).get(published).authorId());
                String profileAuthor = "profile-check-" + UUID.randomUUID();
                sql.insert("localAdminFixture.user", Map.of("id", profileAuthor));
                edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository auditRows =
                        context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository.class);
                AuditEntity older = new AuditEntity(UUID.randomUUID().toString(), "PROFILE", profileAuthor,
                        "旧昵称", "[]", "[]", "PENDING", "", null, 3, UUID.randomUUID().toString(), now, now);
                AuditEntity newer = new AuditEntity(UUID.randomUUID().toString(), "PROFILE", profileAuthor,
                        "新昵称", "[]", "[]", "PENDING", "", null, 3, UUID.randomUUID().toString(), now.plusSeconds(1), now.plusSeconds(1));
                auditRows.insert(older);
                auditRows.insert(newer);
                audits.review(admin, newer.id(), true, "");
                assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                        () -> audits.review(admin, older.id(), true, ""));
                assertEquals("新昵称", context.getBean(edu.scnu.campuswall.domain.profile.service.IProfileService.class)
                        .get(profileAuthor).nickname());
                assertEquals("PENDING", context.getBean(IAuditService.class).lock(older.id()).status());
                checkReportAndFeedback(context, admin, profileAuthor, draft.resourceId());
                checkCommentsAndRemoval(context, admin, profileAuthor, user, draft.resourceId());
                checkCategoryAndSettings(context, admin, category);
                LocalDeletedAuditCheck.run(context, admin, category);
                LocalPaginationCheck.run(context, admin, category);
            });
            System.out.println("PASS：真实HTTP匿名管理请求及无CSRF删除被拒；真实MySQL投稿、封禁后管理列表可见、待审不可公开、人工批准沿用原帖、重复审批拒绝；帖子0/1/19/20/21/40/41条分页及越界校验；测试数据已回滚");
        }
    }

    private static void checkHttpAuthentication(ConfigurableApplicationContext context, int port) throws Exception {
        SqlSessionTemplate sql = context.getBean(SqlSessionTemplate.class);
        String admin = UUID.randomUUID().toString();
        String password = UUID.randomUUID().toString();
        sql.insert("localAdminFixture.admin", Map.of("id", admin,
                "hash", context.getBean(PasswordEncoder.class).encode(password)));
        java.net.CookieManager cookies = new java.net.CookieManager();
        HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
        String base = "http://127.0.0.1:" + port + "/api/admin/v1/";
        try {
            HttpResponse<String> csrf = client.send(HttpRequest.newBuilder(URI.create(base + "csrf")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, csrf.statusCode());
            com.alibaba.fastjson.JSONObject token = com.alibaba.fastjson.JSON.parseObject(csrf.body());
            String originalCookie = cookies.getCookieStore().getCookies().get(0).getValue();
            HttpResponse<String> login = client.send(HttpRequest.newBuilder(URI.create(base + "login"))
                    .header(token.getString("headerName"), token.getString("token"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=" + admin + "&password=" + password)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(204, login.statusCode());
            assertNotEquals(originalCookie, cookies.getCookieStore().getCookies().get(0).getValue());
            HttpClient anonymous = HttpClient.newHttpClient();
            assertEquals(401, anonymous.send(HttpRequest.newBuilder(URI.create(base + "me"))
                    .header("Cookie", "JSESSIONID=" + originalCookie).GET().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            for (String path : List.of("posts", "comments", "audits", "reports", "users", "feedback")) {
                assertEquals(200, client.send(HttpRequest.newBuilder(URI.create(base + path + "/pages"))
                        .GET().build(), HttpResponse.BodyHandlers.ofString()).statusCode(), path);
                for (String query : List.of("page=0", "page=-1", "page=1.5", "page=2147483648", "page=invalid", "size=0", "size=101")) {
                    assertEquals(400, client.send(HttpRequest.newBuilder(URI.create(base + path + "/pages?" + query))
                            .GET().build(), HttpResponse.BodyHandlers.ofString()).statusCode(), path + " " + query);
                }
            }
            for (String path : List.of("categories", "audits/settings", "me")) {
                assertEquals(200, client.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                        HttpResponse.BodyHandlers.ofString()).statusCode(), path);
            }
            assertEquals(403, client.send(HttpRequest.newBuilder(URI.create(base + "posts/nonexistent"))
                    .DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            csrf = client.send(HttpRequest.newBuilder(URI.create(base + "csrf")).GET().build(), HttpResponse.BodyHandlers.ofString());
            token = com.alibaba.fastjson.JSON.parseObject(csrf.body());
            assertEquals(204, client.send(HttpRequest.newBuilder(URI.create(base + "logout"))
                    .header(token.getString("headerName"), token.getString("token"))
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(401, client.send(HttpRequest.newBuilder(URI.create(base + "me")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            edu.scnu.campuswall.test.support.AdminBrowserRunner.run(port, admin, password, List.of("test/real-read.browser.mjs"));
            LocalProfileSnapshotCheck.run(context, admin);
            LocalAuditConcurrencyCheck.run(context, admin);
            LocalRemovalRollbackCheck.run(context, admin, password);
            System.out.println("PASS：真实数据库管理员登录、会话轮换、旧会话拒绝、六类管理列表及42组非法分页参数、无CSRF写入拒绝、退出失效");
        } finally {
            sql.delete("localAdminFixture.removeAdmin", Map.of("id", admin));
        }
    }

    private static void checkReportAndFeedback(ConfigurableApplicationContext context, String admin, String user, String postId) {
        edu.scnu.campuswall.domain.post.service.IReportService reporting =
                context.getBean(edu.scnu.campuswall.domain.post.service.IReportService.class);
        edu.scnu.campuswall.domain.post.service.IReportModerationService reports =
                context.getBean(edu.scnu.campuswall.domain.post.service.IReportModerationService.class);
        long pendingReports = reports.listReportsPage(admin, "pending", 20, 1).total();
        assertTrue(reporting.report(postId, user, "其他", "专用联调举报", List.of()));
        assertFalse(reporting.report(postId, user, "其他", "重复举报", List.of()));
        assertEquals(pendingReports + 1, reports.listReportsPage(admin, "pending", 20, 1).total());
        String reportId = null;
        for (int page = 1; page <= (pendingReports + 20) / 20; page++) {
            for (edu.scnu.campuswall.domain.post.model.entity.ReportEntity item : reports.listReportsPage(admin, "pending", 20, page).items()) {
                if (postId.equals(item.postId()) && user.equals(item.reporterId())) reportId = item.id();
            }
        }
        assertNotNull(reportId);
        String selectedReport = reportId;
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> reports.process(admin, selectedReport, "accepted", " "));
        reports.process(admin, selectedReport, "accepted", "确认成立");
        assertEquals(pendingReports, reports.listReportsPage(admin, "pending", 20, 1).total());
        assertNotNull(context.getBean(IPostService.class).get(postId), "举报成立不自动删除帖子");
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> reports.process(admin, selectedReport, "rejected", "重复处理"));
        edu.scnu.campuswall.domain.post.service.IFeedbackModerationService feedback =
                context.getBean(edu.scnu.campuswall.domain.post.service.IFeedbackModerationService.class);
        long pendingFeedback = feedback.listPage(admin, "pending", 20, 1).total();
        String marker = "专用反馈联调 " + UUID.randomUUID();
        context.getBean(edu.scnu.campuswall.domain.post.service.IFeedbackService.class).feedback(user, marker);
        assertEquals(pendingFeedback + 1, feedback.listPage(admin, "pending", 20, 1).total());
        String feedbackId = null;
        for (int page = 1; page <= (pendingFeedback + 20) / 20; page++) {
            for (edu.scnu.campuswall.domain.post.model.entity.FeedbackEntity item : feedback.listPage(admin, "pending", 20, page).items()) {
                if (marker.equals(item.content())) feedbackId = item.id();
            }
        }
        assertNotNull(feedbackId);
        String selectedFeedback = feedbackId;
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> feedback.process(admin, selectedFeedback, "字".repeat(201)));
        feedback.process(admin, selectedFeedback, "已核实处理");
        assertEquals(pendingFeedback, feedback.listPage(admin, "pending", 20, 1).total());
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> feedback.process(admin, selectedFeedback, "重复处理"));
        System.out.println("PASS：真实MySQL举报去重、成立不删帖、原因必填、重复处理拒绝；反馈处理、201字拒绝、状态分页总数更新及重复处理拒绝");
    }

    private static void checkCommentsAndRemoval(ConfigurableApplicationContext context, String admin, String user, String author, String postId) {
        edu.scnu.campuswall.cases.community.IInteractionCase interactions =
                context.getBean(edu.scnu.campuswall.cases.community.IInteractionCase.class);
        edu.scnu.campuswall.domain.post.service.IInteractionService comments =
                context.getBean(edu.scnu.campuswall.domain.post.service.IInteractionService.class);
        edu.scnu.campuswall.domain.post.model.entity.CommentEntity root = interactions.comment(postId, user, null, "根评论", List.of());
        edu.scnu.campuswall.domain.post.model.entity.CommentEntity reply = interactions.comment(postId, user, root.id(), "回复", List.of());
        edu.scnu.campuswall.domain.post.model.entity.CommentEntity nested = interactions.comment(postId, user, reply.id(), "多级回复", List.of());
        assertEquals(3, comments.status(postId, user).comments());
        IContentModerationService moderation = context.getBean(IContentModerationService.class);
        assertEquals(3, moderation.listCommentsPage(admin, "", postId, 20, 1).total());
        edu.scnu.campuswall.cases.community.IAdminContentRemovalCase removal =
                context.getBean(edu.scnu.campuswall.cases.community.IAdminContentRemovalCase.class);
        removal.removeComment(admin, postId, root.id());
        assertEquals(0, comments.status(postId, user).comments());
        assertTrue(comments.findComments(List.of(root.id(), reply.id(), nested.id())).isEmpty());
        assertEquals(0, moderation.listCommentsPage(admin, "", postId, 20, 1).total());
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> removal.removeComment(admin, postId, root.id()));
        interactions.favorite(postId, user, true);
        assertTrue(comments.status(postId, user).favorited());
        long postsBeforeRemoval = moderation.listPostsPage(admin, author, 20, 1).total();
        removal.removePost(admin, postId);
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> context.getBean(IPostService.class).get(postId));
        assertEquals(postsBeforeRemoval - 1, moderation.listPostsPage(admin, author, 20, 1).total());
        assertTrue(context.getBean(IPostService.class).favorites(user, 1, 20, null).items().isEmpty());
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> removal.removePost(admin, postId));
        System.out.println("PASS：真实MySQL评论及多级回复、数量与管理分页、删除整棵评论树、重复删除拒绝、删帖后详情及收藏不可见");
    }

    private static void checkCategoryAndSettings(ConfigurableApplicationContext context, String admin, String category) {
        edu.scnu.campuswall.domain.post.service.ICategoryManagementService categories =
                context.getBean(edu.scnu.campuswall.domain.post.service.ICategoryManagementService.class);
        edu.scnu.campuswall.domain.post.model.entity.CategoryEntity selected = categories.list(admin).stream()
                .filter((edu.scnu.campuswall.domain.post.model.entity.CategoryEntity item) -> category.equals(item.code()))
                .findFirst().orElseThrow();
        categories.update(admin, selected.id(), "最后保存的分类", 101, false);
        assertFalse(context.getBean(edu.scnu.campuswall.domain.post.service.ICategoryService.class).require(category).publishable());
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate.publish("test", context.getBean(
                        edu.scnu.campuswall.domain.post.service.ICategoryService.class).require(category), "正文", List.of(), "", ""));
        categories.update(admin, selected.id(), "恢复发布分类", 102, true);
        assertEquals("恢复发布分类", context.getBean(edu.scnu.campuswall.domain.post.service.ICategoryService.class).require(category).label());
        String code = "new_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        categories.create(admin, code, "新增联调分类", 103, true);
        assertNotNull(context.getBean(edu.scnu.campuswall.domain.post.service.ICategoryService.class).require(code));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> categories.update(admin, selected.id(), " ", 103, true));
        edu.scnu.campuswall.domain.audit.service.IAuditSettingsService settings =
                context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditSettingsService.class);
        for (boolean aliyun : List.of(false, true)) {
            for (boolean bailian : List.of(false, true)) {
                edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO value =
                        new edu.scnu.campuswall.domain.audit.model.valobj.AuditSettingsVO(aliyun, bailian);
                settings.save(admin, value);
                assertEquals(value, settings.get(admin));
            }
        }
        System.out.println("PASS：真实MySQL分类新增、名称排序及发布资格更新、最后保存生效、空名拒绝；审核开关四组合独立保存（事务回滚，不调用外部服务）");
    }
}
