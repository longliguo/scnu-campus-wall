package edu.scnu.campuswall.test;

import edu.scnu.campuswall.test.support.MemoryTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;
import edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository;
import edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

class AdminAccessApiTest {
    @Test
    void adminLoginRotatesSessionProtectsWritesAndLogoutRevokesAccess() throws Exception {
        try (ServletWebServerApplicationContext context = (ServletWebServerApplicationContext)
                new SpringApplicationBuilder(MemoryTestApplication.class)
                        .properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off").run()) {
            String root = "http://127.0.0.1:" + context.getWebServer().getPort() + "/api/admin/v1";
            String password = java.util.UUID.randomUUID().toString();
            AdminAccountEntity account = new AdminAccountEntity("admin-id", "operator",
                    context.getBean(PasswordEncoder.class).encode(password));
            IAdminAccountRepository accounts = context.getBean(IAdminAccountRepository.class);
            when(accounts.findByUsername("operator")).thenReturn(java.util.Optional.of(account));
            when(accounts.findById("admin-id")).thenReturn(java.util.Optional.of(account));
            java.net.CookieManager cookies = new java.net.CookieManager(null, java.net.CookiePolicy.ACCEPT_ALL);
            HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();
            ObjectMapper json = new ObjectMapper();
            JsonNode csrf = json.readTree(client.send(HttpRequest.newBuilder(URI.create(root + "/csrf")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).body());
            String before = cookies.getCookieStore().getCookies().get(0).getValue();
            HttpResponse<String> login = client.send(HttpRequest.newBuilder(URI.create(root + "/login"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header(csrf.path("headerName").asText(), csrf.path("token").asText())
                    .POST(HttpRequest.BodyPublishers.ofString("username=operator&password=" + password)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(204, login.statusCode());
            assertTrue(cookies.getCookieStore().getCookies().stream().noneMatch((java.net.HttpCookie cookie) -> cookie.getValue().equals(before)));
            String sessionId = cookies.getCookieStore().getCookies().stream()
                    .filter((java.net.HttpCookie cookie) -> cookie.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
            org.springframework.boot.web.embedded.tomcat.TomcatWebServer tomcat =
                    (org.springframework.boot.web.embedded.tomcat.TomcatWebServer) context.getWebServer();
            org.apache.catalina.Context servletContext = (org.apache.catalina.Context) tomcat.getTomcat().getHost().findChild("");
            jakarta.servlet.http.HttpSession session = servletContext.getManager().findSession(sessionId).getSession();
            String securityKey = org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;
            org.springframework.security.core.context.SecurityContext original =
                    (org.springframework.security.core.context.SecurityContext) session.getAttribute(securityKey);
            session.setAttribute(securityKey, new org.springframework.security.core.context.SecurityContextImpl(
                    new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("campus-user", null,
                            java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")))));
            assertEquals(403, client.send(HttpRequest.newBuilder(URI.create(root + "/users")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(403, client.send(HttpRequest.newBuilder(URI.create(root + "/assistant")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            session.setAttribute(securityKey, original);
            for (String path : java.util.List.of("/users", "/posts", "/comments", "/reports", "/me",
                    "/audits/settings", "/assistant")) {
                assertEquals(200, client.send(HttpRequest.newBuilder(URI.create(root + path)).GET().build(),
                        HttpResponse.BodyHandlers.ofString()).statusCode(), path);
            }
            assertEquals(403, client.send(HttpRequest.newBuilder(URI.create(root + "/logout"))
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(403, client.send(HttpRequest.newBuilder(URI.create(root + "/audits/settings"))
                    .header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString("{\"aliyunEnabled\":false,\"bailianEnabled\":true}")).build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            for (String route : java.util.List.of("POST /login", "POST /logout", "POST /audits/missing/decision",
                    "DELETE /posts/missing", "DELETE /posts/missing/comments/missing", "PUT /users/missing/ban",
                    "POST /categories", "PUT /categories/missing", "PUT /reports/missing", "PUT /feedback/missing",
                    "PUT /audits/settings", "PUT /assistant", "POST /assistant/test")) {
                String[] operation = route.split(" ", 2);
                for (String token : java.util.List.of("", "forged-token", csrf.path("token").asText())) {
                    HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(root + operation[1]))
                            .header("Content-Type", "application/json")
                            .method(operation[0], HttpRequest.BodyPublishers.ofString("{}"));
                    if (!token.isEmpty()) request.header(csrf.path("headerName").asText(), token);
                    assertEquals(403, client.send(request.build(), HttpResponse.BodyHandlers.ofString()).statusCode(),
                            "管理写接口缺失、伪造或登录前CSRF均须拒绝：" + route);
                }
            }
            csrf = json.readTree(client.send(HttpRequest.newBuilder(URI.create(root + "/csrf")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).body());
            String endpoint = "https://agents.example/v1/chat/completions";
            String key = java.util.UUID.randomUUID().toString();
            String valid = json.writeValueAsString(java.util.Map.of("enabled", true, "endpoint", endpoint,
                    "apiKey", key));
            for (String payload : java.util.List.of(valid, valid.replace("true", "1"),
                    valid.replace("true", "\"true\""), valid.replace("\"" + key + "\"", "123"))) {
                HttpRequest request = HttpRequest.newBuilder(URI.create(root + "/assistant"))
                        .header(csrf.path("headerName").asText(), csrf.path("token").asText())
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(payload)).build();
                assertEquals(valid.equals(payload) ? 200 : 400,
                        client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
            }
            assertEquals(200, client.send(HttpRequest.newBuilder(URI.create(root + "/audits/settings"))
                    .header(csrf.path("headerName").asText(), csrf.path("token").asText()).header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString("{\"aliyunEnabled\":false,\"bailianEnabled\":true}")).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            JsonNode settings = json.readTree(client.send(HttpRequest.newBuilder(URI.create(root + "/audits/settings")).GET().build(), HttpResponse.BodyHandlers.ofString()).body());
            assertFalse(settings.path("aliyunEnabled").asBoolean());assertTrue(settings.path("bailianEnabled").asBoolean());
            assertEquals(400, client.send(HttpRequest.newBuilder(URI.create(root + "/audits/settings"))
                    .header(csrf.path("headerName").asText(), csrf.path("token").asText()).header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString("{}")).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(204, client.send(HttpRequest.newBuilder(URI.create(root + "/logout"))
                    .header(csrf.path("headerName").asText(), csrf.path("token").asText())
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(401, client.send(HttpRequest.newBuilder(URI.create(root + "/me")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }

    @Test
    void validCsrfDoesNotBypassPasswordVerificationAndRepeatedFailuresAreLimited() throws Exception {
        try (ServletWebServerApplicationContext context = (ServletWebServerApplicationContext)
                new SpringApplicationBuilder(MemoryTestApplication.class)
                        .properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off").run()) {
            String root = "http://127.0.0.1:" + context.getWebServer().getPort() + "/api/admin/v1";
            HttpClient client = HttpClient.newBuilder().cookieHandler(new java.net.CookieManager(null, java.net.CookiePolicy.ACCEPT_ALL)).build();
            JsonNode csrf = new ObjectMapper().readTree(client.send(HttpRequest.newBuilder(URI.create(root + "/csrf")).GET().build(), HttpResponse.BodyHandlers.ofString()).body());
            for (int attempt = 0; attempt < 6; attempt++) {
                HttpResponse<String> result = client.send(HttpRequest.newBuilder(URI.create(root + "/login"))
                        .header("X-Forwarded-For", "203.0.113." + (attempt + 1))
                        .header("Forwarded", "for=203.0.113." + (attempt + 1))
                        .header(csrf.path("headerName").asText(), csrf.path("token").asText())
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("username=unknown-" + attempt + "&password=incorrect")).build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(attempt < 5 ? 401 : 429, result.statusCode());
            }
        }
    }
    @Test
    void managementEndpointsRejectAnonymousAndCampusCredentials() throws Exception {
        try (ServletWebServerApplicationContext context = (ServletWebServerApplicationContext)
                new SpringApplicationBuilder(MemoryTestApplication.class)
                        .properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off").run()) {
            String root = "http://127.0.0.1:" + context.getWebServer().getPort();
            HttpClient client = HttpClient.newHttpClient();
            for (String path : java.util.List.of("/users", "/posts", "/comments", "/reports", "/me",
                    "/audits/settings", "/assistant")) {
                HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(root + "/api/admin/v1" + path))
                        .header("Authorization", "Bearer campus-credential").GET().build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(401, response.statusCode(), path);
            }
            HttpResponse<String> denied = client.send(HttpRequest.newBuilder(URI.create(root + "/api/admin/v1/login"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("username=unknown&password=invalid")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(403, denied.statusCode());
        }
    }
}
