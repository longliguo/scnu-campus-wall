package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository;
import edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity;
import edu.scnu.campuswall.test.support.MemoryTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class AdminMvpApiTest {
    @Test
    void vendorJsonKeepsStrictTypesAndExistingMediaTypeSupport() throws Exception {
        try (Client api = new Client()) {
            api.call(api.admin, "PUT", "/api/admin/v1/audits/settings", null, "application/vnd.campus+json",
                    "{\"aliyunEnabled\":false,\"bailianEnabled\":false}", 200);
            api.call(api.admin, "PUT", "/api/admin/v1/audits/settings", null, "application/vnd.campus+json",
                    "{\"aliyunEnabled\":\"true\",\"bailianEnabled\":false}", 400);
        }
    }

    @Test
    void adminJsonDoesNotCoerceIncorrectScalarTypes() throws Exception {
        try (Client api = new Client()) {
            JsonNode before = api.admin("GET", "/audits/settings", null, 200);
            for (String value : java.util.List.of("\"true\"", "1", "0.5")) {
                api.admin("PUT", "/audits/settings", "{\"aliyunEnabled\":" + value + ",\"bailianEnabled\":false}", 400);
            }
            for (String sort : java.util.List.of("\"1\"", "1.5")) {
                api.admin("POST", "/categories", "{\"code\":\"typed\",\"label\":\"分类\",\"sortOrder\":" + sort + ",\"publishable\":true}", 400);
            }
            api.admin("PUT", "/users/student-a/ban", "{\"banned\":\"true\"}", 400);
            api.admin("POST", "/categories", "{\"code\":\"typed\",\"label\":\"分类\",\"sortOrder\":1,\"publishable\":\"true\"}", 400);
            assertEquals(before, api.admin("GET", "/audits/settings", null, 200));
            api.admin("POST", "/categories", "{\"code\":\"typed\",\"label\":123,\"sortOrder\":1,\"publishable\":true}", 400);
            String token = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            JsonNode draft = api.campus("POST", "/posts", token, "{\"category\":\"life\",\"content\":\"类型校验待审帖子\"}", 201);
            api.processAudits();
            String decision = "/audits/" + draft.path("id").asText() + "/decision";
            api.admin("POST", decision, "{\"approved\":\"false\",\"reason\":\"拒绝\"}", 400);
            api.admin("POST", decision, "{\"approved\":false,\"reason\":123}", 400);
            assertEquals(1, api.admin("GET", "/audits/pages?status=PENDING", null, 200).path("total").asInt());
        }
    }

    @Test
    void pendingAuditRequiresAdminAndRejectReasonAndCannotBeProcessedTwice() throws Exception {
        try (Client api = new Client()) {
            String token = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            JsonNode draft = api.campus("POST", "/posts", token, "{\"category\":\"life\",\"content\":\"待审拒绝测试\"}", 201);
            String path = "/audits/" + draft.path("id").asText() + "/decision";
            assertEquals("WAITING", draft.path("status").asText());
            api.admin("POST", path, "{\"approved\":true}", 400);
            api.processAudits();
            assertEquals(1, api.admin("GET", "/audits/pages", null, 200).path("total").asInt());
            api.call(api.campus, "GET", "/api/admin/v1/audits/pages", token, null, null, 401);
            api.admin("POST", path, "{\"approved\":false}", 400);
            api.admin("POST", path, "{\"approved\":false,\"reason\":\"人工确认违规\"}", 200);
            api.admin("POST", path, "{\"approved\":true}", 400);
            assertEquals(0, api.admin("GET", "/audits/pages", null, 200).path("total").asInt());
            assertEquals("REJECTED", api.campus("GET", "/me/post-records", token, null, 200).path("items").get(0).path("status").asText());
        }
    }

    @Test
    void numberedPagesValidateInputAndReturnTotal() throws Exception {
        try (Client api = new Client()) {
            for (String path : java.util.List.of("posts", "comments", "users", "reports", "feedback")) {
                JsonNode page = api.admin("GET", "/" + path + "/pages?page=1&size=1", null, 200);
                assertTrue(page.has("total"));
                assertTrue(page.path("items").size() <= 1);
                api.admin("GET", "/" + path + "/pages?page=0", null, 400);
                api.admin("GET", "/" + path + "/pages?size=101", null, 400);
                api.call(api.campus, "GET", "/api/admin/v1/" + path + "/pages", null, null, null, 401);
            }
        }
    }

    @Test
    void categoriesCanBeCreatedEditedAndValidateInput() throws Exception {
        try (Client api = new Client()) {
            api.admin("POST", "/categories", "{\"code\":\"news\",\"label\":\"校园资讯\",\"sortOrder\":5,\"publishable\":true}", 201);
            JsonNode first = api.admin("GET", "/categories", null, 200).get(0);
            assertEquals("news", first.path("code").asText());
            String id = first.path("id").asText();
            api.admin("POST", "/categories", "{\"code\":\"news\",\"label\":\"重复\",\"sortOrder\":0,\"publishable\":true}", 400);
            api.admin("PUT", "/categories/" + id, "{\"label\":\"资讯\",\"sortOrder\":99,\"publishable\":false}", 204);
            JsonNode changed = api.admin("GET", "/categories", null, 200);
            JsonNode last = changed.get(changed.size() - 1);
            assertEquals(id, last.path("id").asText());
            assertEquals("资讯", last.path("label").asText());
            assertFalse(last.path("publishable").asBoolean());
            api.admin("PUT", "/categories/" + id, "{\"label\":\" \",\"sortOrder\":0,\"publishable\":true}", 400);
            api.admin("PUT", "/categories/" + id, "{\"label\":\"资讯\",\"sortOrder\":-1,\"publishable\":true}", 400);
            api.admin("POST", "/categories", "{\"code\":\"INVALID!\",\"label\":\"资讯\",\"sortOrder\":0,\"publishable\":true}", 400);
            api.admin("PUT", "/categories/missing", "{\"label\":\"资讯\",\"sortOrder\":0,\"publishable\":true}", 404);
            api.call(api.campus, "GET", "/api/admin/v1/categories", null, null, null, 401);
        }
    }

    @Test
    void categoryChangesReachCampusAndReadOnlyCategoriesRejectPublishing() throws Exception {
        try (Client api = new Client()) {
            api.admin("POST", "/categories", "{\"code\":\"news\",\"label\":\"校园资讯\",\"sortOrder\":1,\"publishable\":true}", 201);
            JsonNode first = api.campusApproved("GET", "/categories", null, null, 200).get(0);
            assertEquals("news", first.path("code").asText());
            assertEquals("校园资讯", first.path("label").asText());
            String categoryId = api.admin("GET", "/categories", null, 200).get(0).path("id").asText();
            api.admin("PUT", "/categories/" + categoryId, "{\"label\":\"资讯新名称\",\"sortOrder\":1,\"publishable\":true}", 204);
            assertEquals("资讯新名称", api.campusApproved("GET", "/categories", null, null, 200).get(0).path("label").asText());
            assertFalse(first.has("enabled"));
            String user = api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            JsonNode published = api.campusApproved("POST", "/posts", user, "{\"category\":\"news\",\"content\":\"动态分类测试\"}", 201);
            assertEquals("资讯新名称", published.path("categoryLabel").asText());
            api.campusApproved("GET", "/posts?category=news", null, null, 200);
            api.admin("PUT", "/categories/" + categoryId, "{\"label\":\"资讯新名称\",\"sortOrder\":1,\"publishable\":false}", 204);
            api.campusApproved("POST", "/posts", user, "{\"category\":\"news\",\"content\":\"修改资格后禁止发布\"}", 400);
            assertFalse(api.campusApproved("GET", "/categories", null, null, 200).get(0).path("publishable").asBoolean());
            api.campusApproved("POST", "/posts", user, "{\"category\":\"feature\",\"content\":\"不允许发布\"}", 400);
            api.campusApproved("POST", "/posts", user, "{\"category\":\"missing\",\"content\":\"不存在分类\"}", 400);
        }
    }

    @Test
    void feedbackPagesAndProcessingAreValidatedAndCannotBeOverwritten() throws Exception {
        try (Client api = new Client()) {
            String user = api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            for (int index = 0; index < 3; index++) {
                api.campusApproved("POST", "/feedback", user, "{\"content\":\"反馈" + index + "\"}", 200);
            }
            JsonNode numbered = api.admin("GET", "/feedback/pages?status=pending&size=2&page=2", null, 200);
            assertEquals(3, numbered.path("total").asInt());
            assertEquals(1, numbered.path("items").size());
            JsonNode beyond = api.admin("GET", "/feedback/pages?status=pending&size=2&page=3", null, 200);
            assertEquals(3, beyond.path("total").asInt());
            assertEquals(0, beyond.path("items").size());
            api.admin("GET", "/feedback/pages?status=invalid", null, 400);
            JsonNode first = api.admin("GET", "/feedback?status=pending&size=2", null, 200);
            assertEquals(2, first.path("items").size());
            assertTrue(first.path("hasMore").asBoolean());
            String cursor = URLEncoder.encode(first.path("nextCursor").asText(), StandardCharsets.UTF_8);
            JsonNode last = api.admin("GET", "/feedback?status=pending&size=2&cursor=" + cursor, null, 200);
            assertEquals(1, last.path("items").size());
            assertFalse(last.path("hasMore").asBoolean());
            String id = first.path("items").get(0).path("id").asText();
            api.admin("PUT", "/feedback/" + id, "{\"remark\":\" \"}", 400);
            api.admin("PUT", "/feedback/" + id, "{\"remark\":\"已核实并修复\"}", 204);
            api.admin("PUT", "/feedback/" + id, "{\"remark\":\"重复处理\"}", 400);
            JsonNode processed = api.admin("GET", "/feedback?status=processed", null, 200).path("items").get(0);
            assertEquals("admin-id", processed.path("processedBy").asText());
            assertEquals("已核实并修复", processed.path("processingRemark").asText());
            assertFalse(processed.has("processedAt"));
            assertFalse(processed.path("updatedAt").isMissingNode());
            assertTrue(java.time.Instant.parse(processed.path("updatedAt").asText())
                    .isAfter(java.time.Instant.parse(processed.path("createdAt").asText())));
            api.admin("GET", "/feedback?status=bad", null, 400);
            api.admin("GET", "/feedback?size=101", null, 400);
            api.admin("GET", "/feedback?cursor=bad", null, 400);
            api.call(api.campus, "GET", "/api/admin/v1/feedback", null, null, null, 401);
        }
    }
    @Test
    void pendingImagesRequireAdminSessionAndCannotBeCachedOrReusedAfterLogout() throws Exception {
        try (Client api = new Client()) {
            String ownerToken = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            String otherToken = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-b\"}", 200).path("token").asText();
            String owner = api.campus("GET", "/me", ownerToken, null, 200).path("id").asText();
            byte[] png = java.util.Base64.getDecoder().decode(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/X7sAAAAASUVORK5CYII=");
            String image = api.context.getBean(edu.scnu.campuswall.domain.post.service.IMediaService.class)
                    .upload(owner, new edu.scnu.campuswall.domain.post.model.entity.MediaUploadCommandEntity(png, "image/png", 1, 1));
            api.campus("PUT", "/me", ownerToken, "{\"nickname\":\"待审头像\",\"avatar\":\"/api/v1/media/" + image + "\"}", 200);
            api.processAudits();
            String imagePath = api.admin("GET", "/audits/pages?status=PENDING", null, 200)
                    .path("items").get(0).path("images").get(0).asText();
            assertEquals("/api/admin/v1/audits/media/" + image, imagePath);
            HttpResponse<byte[]> response = api.admin.send(HttpRequest.newBuilder(URI.create(api.root + imagePath))
                    .GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, response.statusCode());
            assertArrayEquals(png, response.body());
            assertEquals("image/png", response.headers().firstValue("Content-Type").orElseThrow());
            assertEquals("nosniff", response.headers().firstValue("X-Content-Type-Options").orElseThrow());
            assertTrue(response.headers().firstValue("Cache-Control").orElseThrow().contains("no-store"));
            assertTrue(response.headers().firstValue("Cache-Control").orElseThrow().contains("private"));
            for (String token : java.util.List.of("", otherToken)) {
                HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(api.root + imagePath)).GET();
                if (!token.isEmpty()) request.header("Authorization", "Bearer " + token);
                assertEquals(401, api.campus.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode());
            }
            api.campus("GET", "/media/" + image, null, null, 401);
            api.campus("GET", "/media/" + image, otherToken, null, 403);
            api.admin("POST", "/logout", null, 204);
            assertEquals(401, api.admin.send(HttpRequest.newBuilder(URI.create(api.root + imagePath)).GET().build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode());
        }
    }
    @Test
    void restartWithChangedCredentialsRejectsOldSessionAndPassword() throws Exception {
        String oldPassword = UUID.randomUUID().toString();
        String newPassword = UUID.randomUUID().toString();
        HttpClient oldBrowser;
        try (Client before = new Client(oldPassword)) {
            before.admin("GET", "/me", null, 200);
            oldBrowser = before.admin;
        }
        try (Client after = new Client(newPassword)) {
            assertEquals(401, oldBrowser.send(HttpRequest.newBuilder(URI.create(after.root + "/api/admin/v1/me"))
                    .GET().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            JsonNode csrf = after.json.readTree(oldBrowser.send(HttpRequest.newBuilder(
                    URI.create(after.root + "/api/admin/v1/csrf")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).body());
            for (String password : java.util.List.of(oldPassword, newPassword)) {
                int expected = password.equals(oldPassword) ? 401 : 204;
                HttpResponse<String> response = oldBrowser.send(HttpRequest.newBuilder(
                        URI.create(after.root + "/api/admin/v1/login"))
                        .header(csrf.path("headerName").asText(), csrf.path("token").asText())
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("username=operator&password=" + password)).build(),
                        HttpResponse.BodyHandlers.ofString());
                assertEquals(expected, response.statusCode(), "重启更换凭据后的认证结果");
            }
            assertEquals(200, oldBrowser.send(HttpRequest.newBuilder(URI.create(after.root + "/api/admin/v1/me"))
                    .GET().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }
    @Test
    void expiredAdminSessionIsRejected() throws Exception {
        try (Client api = new Client()) {
            java.net.CookieManager cookies = (java.net.CookieManager) api.admin.cookieHandler().orElseThrow();
            String id = cookies.getCookieStore().getCookies().stream().filter((java.net.HttpCookie cookie) -> cookie.getName().equals("JSESSIONID"))
                    .findFirst().orElseThrow().getValue();
            org.springframework.boot.web.embedded.tomcat.TomcatWebServer server =
                    (org.springframework.boot.web.embedded.tomcat.TomcatWebServer) api.context.getWebServer();
            org.apache.catalina.Context web = (org.apache.catalina.Context) server.getTomcat().getHost().findChild("");
            jakarta.servlet.http.HttpSession session = web.getManager().findSession(id).getSession();
            assertEquals(8 * 60 * 60, session.getMaxInactiveInterval());
            session.setMaxInactiveInterval(1);
            Thread.sleep(1500);
            api.admin("GET", "/me", null, 401);
        }
    }
    @Test
    void moderationDeletesOthersContentButCampusUsersCannot() throws Exception {
        try (Client api = new Client()) {
            String first = api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            String second = api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-b\"}", 200).path("token").asText();
            String post = api.campusApproved("POST", "/posts", first, "{\"category\":\"life\",\"content\":\"管理端删除验证\"}", 201).path("id").asText();
            String comment = api.campusApproved("POST", "/posts/" + post + "/comments", second, "{\"content\":\"评论验证\"}", 201).path("id").asText();
            api.campusApproved("DELETE", "/posts/" + post, second, null, 403);
            api.campusApproved("DELETE", "/posts/" + post + "/comments/" + comment, first, null, 403);
            assertEquals(1, api.admin("GET", "/posts?keyword=" + post, null, 200).path("items").size());
            api.admin("DELETE", "/posts/" + post + "/comments/" + comment, null, 204);
            assertEquals(0, api.admin("GET", "/comments?postId=" + post, null, 200).path("items").size());
            api.admin("DELETE", "/posts/" + post, null, 204);
            api.campusApproved("GET", "/posts/" + post, first, null, 404);
            assertEquals(0, api.admin("GET", "/posts?keyword=" + post, null, 200).path("items").size());
            api.admin("DELETE", "/posts/" + post, null, 404);
        }
    }

    @Test
    void reportProcessingValidatesReasonAndCannotBeOverwritten() throws Exception {
        try (Client api = new Client()) {
            String user = api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            String post = api.campusApproved("POST", "/posts", user, "{\"category\":\"life\",\"content\":\"举报验证\"}", 201).path("id").asText();
            api.campusApproved("POST", "/reports", user, "{\"postId\":\"" + post + "\",\"type\":\"其他\",\"reason\":\"测试举报\"}", 200);
            JsonNode report = api.admin("GET", "/reports?status=pending", null, 200).path("items").get(0);
            String id = report.path("id").asText();
            api.admin("PUT", "/reports/" + id, "{\"status\":\"accepted\",\"reason\":\" \"}", 400);
            api.admin("PUT", "/reports/" + id, "{\"status\":\"pending\",\"reason\":\"测试\"}", 400);
            api.admin("PUT", "/reports/" + id, "{\"status\":\"accepted\",\"reason\":\"核实成立\"}", 204);
            api.admin("PUT", "/reports/" + id, "{\"status\":\"rejected\",\"reason\":\"重复处理\"}", 400);
            JsonNode processed = api.admin("GET", "/reports?status=accepted", null, 200).path("items").get(0);
            assertEquals("admin-id", processed.path("processedBy").asText());
            assertFalse(processed.path("processedAt").isNull());
            assertEquals(0, api.admin("GET", "/reports?status=pending", null, 200).path("items").size());
        }
    }

    @Test
    void banRevokesOldTokensAndUnbanDoesNotReviveThemAndListsValidatePagination() throws Exception {
        try (Client api = new Client()) {
            String token = api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            api.admin("PUT", "/users/student-a/ban", "{}", 400);
            api.admin("PUT", "/users/student-a/ban", "{\"banned\":true}", 204);
            api.campusApproved("GET", "/me", token, null, 401);
            api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 403);
            api.admin("PUT", "/users/student-a/ban", "{\"banned\":false}", 204);
            api.campusApproved("GET", "/me", token, null, 401);
            api.campusApproved("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200);
            JsonNode first = api.admin("GET", "/users?size=1", null, 200);
            assertTrue(first.path("hasMore").asBoolean());
            String cursor = URLEncoder.encode(first.path("nextCursor").asText(), StandardCharsets.UTF_8);
            JsonNode next = api.admin("GET", "/users?size=1&cursor=" + cursor, null, 200);
            assertFalse(next.path("hasMore").asBoolean());
            assertNotEquals(first.path("items").get(0).path("id"), next.path("items").get(0).path("id"));
            api.admin("GET", "/users?size=101", null, 400);
            api.admin("GET", "/posts?cursor=bad", null, 400);
            api.admin("GET", "/reports?status=bad", null, 400);
        }
    }

    private static final class Client implements AutoCloseable {
        private final ServletWebServerApplicationContext context;
        private final String root;
        private final HttpClient admin;
        private final HttpClient campus = HttpClient.newHttpClient();
        private final ObjectMapper json = new ObjectMapper();
        private String csrfHeader;
        private String csrfToken;
        Client() throws Exception {
            this(UUID.randomUUID().toString());
        }
        Client(String password) throws Exception {
            context = (ServletWebServerApplicationContext) new SpringApplicationBuilder(MemoryTestApplication.class)
                    .properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off").run();
            root = "http://127.0.0.1:" + context.getWebServer().getPort();
            IAdminAccountRepository accounts = context.getBean(IAdminAccountRepository.class);
            AdminAccountEntity account = new AdminAccountEntity("admin-id", "operator", context.getBean(PasswordEncoder.class).encode(password));
            when(accounts.findByUsername("operator")).thenReturn(Optional.of(account));
            when(accounts.findById("admin-id")).thenReturn(Optional.of(account));
            admin = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
            refreshCsrf();
            call(admin, "POST", "/api/admin/v1/login", null, "application/x-www-form-urlencoded",
                    "username=operator&password=" + password, 204);
            refreshCsrf();
        }
        private void refreshCsrf() throws Exception {
            JsonNode csrf = call(admin, "GET", "/api/admin/v1/csrf", null, null, null, 200);
            csrfHeader = csrf.path("headerName").asText();
            csrfToken = csrf.path("token").asText();
        }
        JsonNode admin(String method, String path, String body, int status) throws Exception {
            return call(admin, method, "/api/admin/v1" + path, null, "application/json", body, status);
        }
        JsonNode campusApproved(String method, String path, String token, String body, int status) throws Exception {
            context.getBean(edu.scnu.campuswall.test.support.MutableAuditClock.class).advanceSeconds(61);
            JsonNode receipt = campus(method, path, token, body, status);
            if (!receipt.has("status") || !receipt.has("resourceId")) return receipt;
            if ("WAITING".equals(receipt.path("status").asText())) processAudits();
            if ("PENDING".equals(context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditService.class).lock(receipt.path("id").asText()).status())) admin("POST", "/audits/" + receipt.path("id").asText() + "/decision", "{\"approved\":true}", 200);
            String resource = context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditService.class)
                    .lock(receipt.path("id").asText()).resourceId();
            if (path.equals("/posts")) return campus("GET", "/posts/" + resource, token, null, 200);
            return json.createObjectNode().put("id", resource);
        }
        void processAudits() {
            new edu.scnu.campuswall.domain.audit.service.impl.PostAuditProcessingServiceImpl(
                    context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditProcessingRepository.class),
                    context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository.class),
                    context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditService.class),
                    context.getBean(edu.scnu.campuswall.test.support.MutableAuditClock.class),
                    context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditCompletionService.class)).processPendingPosts();
        }
        JsonNode campus(String method, String path, String token, String body, int status) throws Exception {
            return call(campus, method, "/api/v1" + path, token, "application/json", body, status);
        }
        private JsonNode call(HttpClient client, String method, String path, String token, String type, String body, int status) throws Exception {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(root + path)).method(method,
                    body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            if (type != null) request.header("Content-Type", type);
            if (token != null) request.header("Authorization", "Bearer " + token);
            if (client == admin && !method.equals("GET") && csrfHeader != null) request.header(csrfHeader, csrfToken);
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(status, response.statusCode(), method + " " + path);
            return response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
        }
        @Override public void close() { context.close(); }
    }
}
