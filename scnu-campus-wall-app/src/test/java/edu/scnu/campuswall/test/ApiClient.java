package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.scnu.campuswall.Application;
import edu.scnu.campuswall.test.support.MemoryTestApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ApiClient implements AutoCloseable {
    private final ServletWebServerApplicationContext context;
    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

    ApiClient(boolean dev) {
        context = (ServletWebServerApplicationContext) new SpringApplicationBuilder(dev ? MemoryTestApplication.class : Application.class)
                .properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off",
                        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration").run();
    }

    JsonNode call(String method, String path, String token, String body, int status) throws Exception {
        return call(method, path, token, "application/json", body == null ? null :
                body.getBytes(java.nio.charset.StandardCharsets.UTF_8), status);
    }

    JsonNode call(String method, String path, String token, String type, byte[] body, int status) throws Exception {
        HttpRequest.Builder request =
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + context.getWebServer().getPort()
                + "/api/v1" + path)).method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(body));
        if (body != null) request.header("Content-Type", type);
        if (token != null) request.header("Authorization", "Bearer " + token);
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), response.body());
        return response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
    }

    /** 旧社区流程用明确的审核通过前置步骤构造已公开内容；审核行为测试使用原始 call。 */
    JsonNode approvedCall(String method, String path, String token, String body, int status) throws Exception {
        context.getBean(edu.scnu.campuswall.test.support.MutableAuditClock.class).advanceSeconds(61);
        JsonNode receipt = call(method, path, token, body, status);
        if (!receipt.has("status") || !receipt.has("resourceId")) return receipt;
        String id = receipt.path("id").asText();
        if ("WAITING".equals(receipt.path("status").asText())) processAudits();
        edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository accounts =
                context.getBean(edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository.class);
        org.mockito.Mockito.when(accounts.findById("audit-test-admin")).thenReturn(java.util.Optional.of(
                new edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity("audit-test-admin", "reviewer", "unused")));
        if ("PENDING".equals(context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditService.class).lock(id).status()))
            context.getBean(edu.scnu.campuswall.cases.audit.IContentAuditCase.class).review("audit-test-admin", id, true, "测试确认通过");
        edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit = context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditService.class).lock(id);
        String user = audit.authorId();
        if (path.equals("/me")) return call("GET", "/me", token, null, 200);
        if (path.equals("/posts")) {
            edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate post = context.getBean(edu.scnu.campuswall.domain.post.service.IPostService.class).get(audit.resourceId());
            return json.valueToTree(context.getBean(edu.scnu.campuswall.trigger.http.user.mapper.PostResponseMapper.class)
                    .dto(context.getBean(edu.scnu.campuswall.cases.community.IPostViewCase.class).detail(post, user, true)));
        }
        String postId = path.split("/")[2];
        return json.valueToTree(edu.scnu.campuswall.trigger.http.user.mapper.CommunityResponseMapper.comment(
                context.getBean(edu.scnu.campuswall.cases.community.ICommunityViewCase.class).comment(
                        context.getBean(edu.scnu.campuswall.domain.post.service.IInteractionService.class).requireComment(postId, audit.resourceId()), user)));
    }

    void rejectAudit(String id, String reason) {
        decideAudit(id, false, reason);
    }

    void approveAudit(String id) {
        decideAudit(id, true, "测试确认通过");
    }

    private void decideAudit(String id, boolean approved, String reason) {
        processAudits();
        edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository accounts =
                context.getBean(edu.scnu.campuswall.domain.admin.adapter.repository.IAdminAccountRepository.class);
        org.mockito.Mockito.when(accounts.findById("audit-test-admin")).thenReturn(java.util.Optional.of(
                new edu.scnu.campuswall.domain.admin.model.entity.AdminAccountEntity("audit-test-admin", "reviewer", "unused")));
        context.getBean(edu.scnu.campuswall.cases.audit.IContentAuditCase.class).review("audit-test-admin", id, approved, reason);
    }

    void elapseSeconds(long seconds) { context.getBean(edu.scnu.campuswall.test.support.MutableAuditClock.class).advanceSeconds(seconds); }

    void seedAudit(edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit) {
        boolean processing = "PROCESSING".equals(audit.status());
        java.time.Instant now = context.getBean(edu.scnu.campuswall.test.support.MutableAuditClock.class).instant();
        edu.scnu.campuswall.domain.audit.model.entity.AuditEntity initial = processing
                ? new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity(audit.id(), audit.scene(), audit.authorId(),
                        audit.text(), audit.imagesJson(), audit.payload(), "WAITING", audit.reason(), audit.resourceId(),
                        audit.ruleVersion(), audit.contentHash(), now, now, audit.source()) : audit;
        context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository.class).insert(initial);
        if (processing) {
            org.junit.jupiter.api.Assertions.assertTrue(context.getBean(
                    edu.scnu.campuswall.domain.audit.adapter.repository.IAuditProcessingRepository.class)
                    .claim(audit.id(), "fixture-claim", now, now.plusSeconds(300)));
        }
    }

    edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit(String id) {
        return context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditService.class).lock(id);
    }

    void processAudits() {
        new edu.scnu.campuswall.domain.audit.service.impl.PostAuditProcessingServiceImpl(
                context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditProcessingRepository.class),
                context.getBean(edu.scnu.campuswall.domain.audit.adapter.repository.IAuditRepository.class),
                context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditService.class),
                context.getBean(edu.scnu.campuswall.test.support.MutableAuditClock.class),
                context.getBean(edu.scnu.campuswall.domain.audit.service.IAuditCompletionService.class)).processPendingPosts();
    }

    String login(String account) throws Exception {
        return call("POST", "/dev/sessions", null, "{\"account\":\"" + account + "\"}", 200)
                .path("token").asText();
    }

    @Override
    public void close() {
        context.close();
    }

    java.net.URI chatSocketUri() { return java.net.URI.create("ws://127.0.0.1:" + context.getWebServer().getPort() + "/ws/chat"); }
    <T> T bean(Class<T> type) { return context.getBean(type); }
}
