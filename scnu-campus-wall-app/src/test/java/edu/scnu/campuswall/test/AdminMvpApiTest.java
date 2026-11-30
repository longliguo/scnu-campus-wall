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
            String first = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            String second = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-b\"}", 200).path("token").asText();
            String post = api.campus("POST", "/posts", first, "{\"category\":\"life\",\"content\":\"管理端删除验证\"}", 201).path("id").asText();
            String comment = api.campus("POST", "/posts/" + post + "/comments", second, "{\"content\":\"评论验证\"}", 201).path("id").asText();
            api.campus("DELETE", "/posts/" + post, second, null, 403);
            api.campus("DELETE", "/posts/" + post + "/comments/" + comment, first, null, 403);
            assertEquals(1, api.admin("GET", "/posts?keyword=" + post, null, 200).path("items").size());
            api.admin("DELETE", "/posts/" + post + "/comments/" + comment, null, 204);
            assertEquals(0, api.admin("GET", "/comments?postId=" + post, null, 200).path("items").size());
            api.admin("DELETE", "/posts/" + post, null, 204);
            api.campus("GET", "/posts/" + post, first, null, 404);
            assertEquals(0, api.admin("GET", "/posts?keyword=" + post, null, 200).path("items").size());
            api.admin("DELETE", "/posts/" + post, null, 404);
        }
    }

    @Test
    void reportProcessingValidatesReasonAndCannotBeOverwritten() throws Exception {
        try (Client api = new Client()) {
            String user = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            String post = api.campus("POST", "/posts", user, "{\"category\":\"life\",\"content\":\"举报验证\"}", 201).path("id").asText();
            api.campus("POST", "/reports", user, "{\"postId\":\"" + post + "\",\"type\":\"其他\",\"reason\":\"测试举报\"}", 200);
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
            String token = api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200).path("token").asText();
            api.admin("PUT", "/users/student-a/ban", "{}", 400);
            api.admin("PUT", "/users/student-a/ban", "{\"banned\":true}", 204);
            api.campus("GET", "/me", token, null, 401);
            api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 403);
            api.admin("PUT", "/users/student-a/ban", "{\"banned\":false}", 204);
            api.campus("GET", "/me", token, null, 401);
            api.campus("POST", "/dev/sessions", null, "{\"account\":\"student-a\"}", 200);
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
            context = (ServletWebServerApplicationContext) new SpringApplicationBuilder(MemoryTestApplication.class)
                    .properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off").run();
            root = "http://127.0.0.1:" + context.getWebServer().getPort();
            String password = UUID.randomUUID().toString();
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
