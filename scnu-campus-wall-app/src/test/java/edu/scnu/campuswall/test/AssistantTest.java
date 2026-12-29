package edu.scnu.campuswall.test;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import edu.scnu.campuswall.api.dto.AssistantDTO.*;
import edu.scnu.campuswall.domain.admin.service.IAdminAccountService;
import edu.scnu.campuswall.domain.assistant.adapter.repository.IAssistantRepository;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantSettingsVO;
import edu.scnu.campuswall.domain.assistant.model.valobj.AssistantTurnVO;
import edu.scnu.campuswall.domain.assistant.service.impl.AssistantServiceImpl;
import edu.scnu.campuswall.infrastructure.adapter.port.AssistantPort;
import edu.scnu.campuswall.infrastructure.adapter.repository.FileAssistantRepository;
import edu.scnu.campuswall.infrastructure.gateway.AssistantClient;
import edu.scnu.campuswall.trigger.http.admin.AdminAssistantController;
import edu.scnu.campuswall.trigger.http.admin.AdminPrincipal;
import edu.scnu.campuswall.trigger.http.user.AssistantController;
import edu.scnu.campuswall.trigger.http.user.BearerTokenHttpResolver;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletResponse;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 本机模拟助手服务，验证认证、配置持久化和流式问答。
 *
 * @author llg
 * @since 2026/12/16
 */
class AssistantTest {
    @TempDir
    Path directory;
    private final String key = UUID.randomUUID().toString();
    private final String master = Base64.getEncoder().encodeToString(new SecureRandom().generateSeed(32));
    private final IAdminAccountService admins = mock(IAdminAccountService.class);
    private final AssistantPort port = new AssistantPort(
            new AssistantClient(new MockEnvironment().withProperty("spring.profiles.active", "local")));

    private FileAssistantRepository store() {
        return new FileAssistantRepository(directory.toString(), master);
    }

    @Test
    void historyUsesOnlyAuthenticatedIdentityAndHandlesUnconfiguredService() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            api.call("GET", "/assistant", null, null, 401);
            api.call("POST", "/assistant", UUID.randomUUID().toString(), "{}", 401);
            String first = api.login("student-a");
            String second = api.login("student-b");
            IAssistantRepository repository = api.bean(IAssistantRepository.class);
            when(repository.history("student-a")).thenReturn(List.of(
                    new AssistantTurnVO("问题一", "回答一", 1L),
                    new AssistantTurnVO("问题二", "回答二", 2L)));
            JsonNode preview = api.call("GET", "/assistant?preview=true", first, null, 200);
            assertEquals("校园墙助手暂未开放", preview.path("welcome").asText());
            assertEquals(1, preview.path("turns").size());
            assertEquals("回答二", preview.path("turns").get(0).path("answer").asText());
            assertEquals(2, api.call("GET", "/assistant", first, null, 200).path("turns").size());
            assertTrue(api.call("GET", "/assistant?user=student-a", second, null, 200).path("turns").isEmpty());
            api.call("GET", "/assistant?preview=invalid", first, null, 400);
            api.call("POST", "/assistant", first, "{}", 400);
            api.call("POST", "/assistant", first, "{\"question\":123}", 400);
            api.call("POST", "/assistant", first, JSON.toJSONString(new QuestionRequestDTO("问".repeat(2001))), 400);
        }
    }

    @Test
    void readsLegacySettingsWithoutChangingHistory() throws Exception {
        FileAssistantRepository repo = store();
        repo.append("a", new AssistantTurnVO("旧问题", "旧回答", 1L));
        String endpoint = "https://agents.example/v1/chat/completions";
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeBoolean(true);
            out.writeUTF(endpoint);
            out.writeUTF("legacy-model");
            out.writeUTF("旧欢迎语");
            out.writeUTF(key);
            byte[] nonce = new byte[12];
            new SecureRandom().nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(Base64.getDecoder().decode(master), "AES"),
                    new GCMParameterSpec(128, nonce));
            cipher.updateAAD("settings".getBytes(StandardCharsets.UTF_8));
            try (OutputStream file = Files.newOutputStream(directory.resolve("settings"))) {
                file.write(nonce);
                file.write(cipher.doFinal(bytes.toByteArray()));
            }
        }
        AssistantSettingsVO value = repo.settings();
        assertEquals(endpoint, value.endpoint());
        assertTrue(value.enabled() && key.equals(value.key()));
        assertEquals("旧回答", repo.history("a").get(0).answer());
    }

    @Test
    void firstSaveWithoutEnvironmentAndReopen() {
        FileAssistantRepository local = new FileAssistantRepository(directory.toString(), "");
        AssistantServiceImpl assistant = new AssistantServiceImpl(admins, local, port);
        AdminAssistantController admin = new AdminAssistantController(assistant);
        AdminPrincipal principal = new AdminPrincipal("admin", "admin", null);
        String endpoint = "https://agents.example/v1/chat/completions";
        admin.save(principal, new SettingsRequestDTO(true, endpoint, key));
        local.append("a", new AssistantTurnVO("问题", "回答", 1L));
        FileAssistantRepository reopened = new FileAssistantRepository(directory.toString(), "");
        assertTrue(reopened.settings().key().equals(key));
        assertEquals("回答", reopened.history("a").get(0).answer());
        assertThrows(BusinessException.class, () -> store().settings());
    }

    @Test
    void acceptsHttpAndHttpsEndpoints() {
        AssistantServiceImpl assistant = new AssistantServiceImpl(admins, store(), port);
        AdminAssistantController admin = new AdminAssistantController(assistant);
        AdminPrincipal principal = new AdminPrincipal("admin", "admin", null);
        for (String scheme : java.util.List.of("http", "https")) {
            for (String host : java.util.List.of("127.0.0.1", "localhost", "[::1]", "192.168.1.2", "ai.example")) {
                String endpoint = scheme + "://" + host + ":8090/v1/chat/completions";
                admin.save(principal, new SettingsRequestDTO(true, endpoint, key));
                assertEquals(endpoint, admin.get(principal).endpoint());
            }
        }
        for (String endpoint : java.util.List.of(
                "ftp://ai.example/v1/chat/completions",
                "file:///v1/chat/completions",
                "http://localhost@ai.example/v1/chat/completions",
                "http://user@localhost/v1/chat/completions",
                "http://localhost/v1/chat/completions?extra=1",
                "http://localhost/v1/chat/completions#fragment",
                "https://ai.example:0/v1/chat/completions",
                "https://ai.example:65536/v1/chat/completions",
                "https://ai.example:/v1/chat/completions",
                "https://ai.example/v1/chat/%63ompletions",
                "http:///v1/chat/completions",
                "http://localhost/chat/completions")) {
            assertThrows(BusinessException.class,
                    () -> admin.save(principal, new SettingsRequestDTO(true, endpoint, key)));
        }
    }

    @Test
    void settingsAndAuthentication() {
        AssistantServiceImpl assistant = new AssistantServiceImpl(admins, store(), port);
        AdminAssistantController admin = new AdminAssistantController(assistant);
        AdminPrincipal principal = new AdminPrincipal("admin", "admin", null);
        String endpoint = "https://ai.example/v1/chat/completions";
        for (String invalid : List.of("https:///v1/chat/completions", "https://ai.example/chat/completions",
                "ftp://ai.example/v1/chat/completions")) {
            assertThrows(BusinessException.class,
                    () -> admin.save(principal, new SettingsRequestDTO(true, invalid, key)));
        }
        admin.save(principal, new SettingsRequestDTO(true, endpoint, key));
        assertTrue(admin.get(principal).configured());
        assertFalse(JSON.toJSONString(admin.get(principal)).contains(key));
        assertFalse(JSON.toJSONString(admin.get(principal)).contains("model"));
        assertFalse(JSON.toJSONString(admin.get(principal)).contains("welcome"));
        admin.save(principal, new SettingsRequestDTO(false, endpoint, ""));
        assertTrue(store().settings().key().equals(key));
        assertThrows(BusinessException.class,
                () -> admin.save(principal, new SettingsRequestDTO(true, endpoint.replace("v1", "v2"), "")));
        assertEquals("校园墙助手暂未开放", assistant.welcome());
        assertThrows(BusinessException.class, () -> assistant.ask("a", "你好", (String text) -> fail()));
        String other = "https://other.example/v1/chat/completions";
        assertThrows(BusinessException.class, () -> admin.save(principal, new SettingsRequestDTO(true, other, "")));
        admin.save(principal, new SettingsRequestDTO(true, other, UUID.randomUUID().toString()));
        assertEquals(other, admin.get(principal).endpoint());
        verify(admins, atLeastOnce()).requireAdmin("admin");
        AssistantController controller = new AssistantController(assistant, new BearerTokenHttpResolver(null));
        assertThrows(BusinessException.class, () -> controller.history(null, false));
        assertThrows(BusinessException.class, () -> new FileAssistantRepository(directory.toString(), "").settings());
    }

    @Test
    void productionRejectsPlaintextBeforeSendingSavedSettingsOrHistory() {
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");
        AssistantPort securePort = new AssistantPort(new AssistantClient(production));
        AssistantSettingsVO saved = new AssistantSettingsVO(true, "http://127.0.0.1:8090/v1/chat/completions", key);
        AssistantServiceImpl service = new AssistantServiceImpl(admins, store(), securePort);
        AdminAssistantController controller = new AdminAssistantController(service);
        AdminPrincipal principal = new AdminPrincipal("admin", "admin", null);
        assertThrows(BusinessException.class,
                () -> controller.save(principal, new SettingsRequestDTO(true, saved.endpoint(), key)));
        assertFalse(store().settings().enabled());
        assertTrue(assertThrows(BusinessException.class, () -> securePort.welcome(saved))
                .getMessage().contains("HTTPS"));
        assertTrue(assertThrows(BusinessException.class,
                () -> securePort.ask(saved, List.of(), "问题", (String text) -> fail())).getMessage().contains("HTTPS"));
    }

    @Test
    void streamingAndIsolation() throws IOException {
        FileAssistantRepository repo = store();
        AssistantServiceImpl assistant = new AssistantServiceImpl(admins, repo, port);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicBoolean valid = new AtomicBoolean();
        AtomicReference<String> ending = new AtomicReference<>("data: [DONE]\n\n");
        AtomicReference<String> welcome = new AtomicReference<>("agents 配置的欢迎语");
        server.createContext("/openapi/v1/assistant", (HttpExchange exchange) -> {
            try (exchange) {
                assertEquals("GET", exchange.getRequestMethod());
                assertTrue(("Bearer " + key).equals(exchange.getRequestHeaders().getFirst("Authorization")));
                assertEquals("campus-wall", exchange.getRequestHeaders().getFirst("X-Campus-User"));
                exchange.sendResponseHeaders(200, 0);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(JSON.toJSONBytes(java.util.Map.of("welcome", welcome.get())));
                }
            }
        });
        server.createContext("/v1/chat/completions", (HttpExchange exchange) -> {
            try (exchange) {
                JSONObject request = JSON.parseObject(new String(exchange.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8));
                valid.set(("Bearer " + key).equals(exchange.getRequestHeaders().getFirst("Authorization"))
                        && request.getBooleanValue("stream") && !request.containsKey("model")
                        && request.getJSONArray("messages").size() == 11);
                exchange.sendResponseHeaders(200, 0);
                try (OutputStream out = exchange.getResponseBody()) {
                    String data = "data: {\"choices\":[{\"delta\":{\"content\":\"你好\\n校园\"}}]}\n\n";
                    out.write((data + ending.get()).getBytes(StandardCharsets.UTF_8));
                }
            }
        });
        server.start();
        try {
            String endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions";
            repo.save(new AssistantSettingsVO(true, endpoint, key));
            assertEquals(welcome.get(), assistant.welcome());
            welcome.set("更新后的欢迎语");
            assertEquals(welcome.get(), assistant.welcome());
            for (long i = 0; i < 20; i++) {
                repo.append("a", new AssistantTurnVO("问题", "回复", i));
            }
            BearerTokenHttpResolver sessions = mock(BearerTokenHttpResolver.class);
            when(sessions.requireUser(key)).thenReturn("a");
            AssistantController controller = new AssistantController(assistant, sessions);
            MockHttpServletResponse response = new MockHttpServletResponse();
            controller.ask(key, new QuestionRequestDTO("问题"), response);
            assertTrue(valid.get());
            assertTrue(response.getContentAsString().contains("data: done:"));
            assertEquals(20, repo.history("a").size());
            assertTrue(repo.history("b").isEmpty());
            assertEquals("你好\n校园", controller.history(key, true).turns().get(0).answer());
            for (String invalid : List.of("",
                    ":" + "x".repeat(150000) + "\n\ndata: [DONE]\n\n",
                    "data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"length\"}]}\n\ndata: [DONE]\n\n",
                    "data: {\"choices\":[{\"delta\":{\"content\":42}}]}\n\ndata: [DONE]\n\n",
                    "data: {\"choices\":[{\"delta\":{\"content\":\"" + "问".repeat(16000)
                            + "\"}}]}\n\ndata: [DONE]\n\n")) {
                ending.set(invalid);
                assertThrows(BusinessException.class,
                        () -> assistant.ask("a", "再问", (String text) -> assertFalse(text.isEmpty())));
                assertEquals(1L, repo.history("a").get(0).time());
            }
            ending.set("data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n");
            assistant.ask("a", "问".repeat(2000), (String text) -> assertFalse(text.isEmpty()));
            assertEquals(2L, repo.history("a").get(0).time());
            assistant.ask("a", "先问", (String text) -> {
                assertThrows(BusinessException.class,
                        () -> assistant.ask("a", "重复", (String ignored) -> fail()));
                assistant.ask("b", "另一位用户", (String part) -> assertFalse(part.isBlank()));
            });
            assertEquals("先问", repo.history("a").get(19).question());
            assertEquals("另一位用户", repo.history("b").get(0).question());
            assertThrows(BusinessException.class, () -> controller.ask(key, new QuestionRequestDTO(" "), response));
            welcome.set("");
            assertThrows(BusinessException.class, assistant::welcome);
            welcome.set("x".repeat(201));
            assertThrows(BusinessException.class, assistant::welcome);
        } finally {
            server.stop(0);
        }
    }
}
