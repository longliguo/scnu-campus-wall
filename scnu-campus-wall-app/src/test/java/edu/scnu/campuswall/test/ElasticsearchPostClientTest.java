package edu.scnu.campuswall.test;

import com.sun.net.httpserver.HttpExchange;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.sun.net.httpserver.HttpServer;
import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchBulkRequestDTO;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchBulkResponseDTO;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.io.OutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ElasticsearchPostClientTest {
    @Test
    void preservesEveryTaskAndHandlesPartialBulkFailureWithoutLeakingResponse() throws Exception {
        AtomicReference<String> body = new AtomicReference<String>();
        AtomicInteger calls = new AtomicInteger();
        String privateMarker = UUID.randomUUID().toString();
        try (Fixture fixture = new Fixture(200, 200, """
                {"items":[{"index":{"_id":"p1","status":201}},
                {"index":{"_id":"p1","status":400,"error":{"reason":"%s"}}}]}
                """.formatted(privateMarker), body, calls)) {
            List<PostSearchBulkResponseDTO> results = fixture.gateway.bulk(List.of(request(1L), request(2L)));
            assertEquals(2, results.size());
            assertTrue(results.get(0).success());
            assertFalse(results.get(1).success());
            assertEquals("ES 字段或请求格式错误", results.get(1).errorReason());
            assertFalse(results.toString().contains(privateMarker));
            assertEquals(4, body.get().lines().count());
            assertEquals(1, calls.get());
            assertEquals(0, fixture.creations.get());
            assertTrue(body.get().endsWith("\n"));
        }
    }

    @Test
    void reportsAuthenticationFailureOnceWithoutRetry() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (Fixture fixture = new Fixture(200, 401, "{}", new AtomicReference<>(), calls)) {
            List<PostSearchBulkResponseDTO> results = fixture.gateway.bulk(List.of(request(1L)));
            assertFalse(results.get(0).success());
            assertEquals("ES 认证失败", results.get(0).errorReason());
            assertEquals(1, calls.get());
        }
    }

    @Test
    void rejectsMissingOrMisassociatedBulkResults() throws Exception {
        for (String response : List.of("{\"items\":[]}", "{\"items\":[null]}",
                "{\"items\":[{\"index\":{\"_id\":\"wrong\",\"status\":201}}]}")) {
            try (Fixture fixture = new Fixture(200, 200, response, new AtomicReference<>(), new AtomicInteger())) {
                PostSearchBulkResponseDTO result = fixture.gateway.bulk(List.of(request(1L))).get(0);
                assertFalse(result.success());
                assertEquals("ES 响应格式无效", result.errorReason());
            }
        }
    }

    @Test
    void createsMissingIndexWithConfiguredMappingBeforeWriting() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (Fixture fixture = new Fixture(404, 200,
                "{\"items\":[{\"index\":{\"_id\":\"p1\",\"status\":201}}]}", new AtomicReference<>(), calls)) {
            PostSearchBulkResponseDTO result = fixture.gateway.bulk(List.of(request(1L))).get(0);
            assertTrue(result.success());
            assertEquals(1, fixture.creations.get());
            assertEquals(1, calls.get());
            JSONObject definition = JSON.parseObject(fixture.indexDefinition.get());
            assertEquals("strict", definition.getJSONObject("mappings").getString("dynamic"));
            assertEquals("post_text", definition.getJSONObject("mappings").getJSONObject("properties")
                    .getJSONObject("content").getString("analyzer"));
        }
    }

    @Test
    void reportsIndexInitializationFailureWithoutParsingEmptyErrorBody() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (Fixture fixture = new Fixture(404, 200, "", new AtomicReference<>(), calls, 503, "")) {
            PostSearchBulkResponseDTO result = fixture.gateway.bulk(List.of(request(1L))).get(0);
            assertFalse(result.success());
            assertEquals("ES 请求失败（HTTP 503）", result.errorReason());
            assertEquals(1, fixture.creations.get());
            assertEquals(0, calls.get());
        }
    }

    @Test
    void continuesWritingWhenAnotherRequestHasCreatedIndex() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (Fixture fixture = new Fixture(404, 200,
                "{\"items\":[{\"index\":{\"_id\":\"p1\",\"status\":201}}]}", new AtomicReference<>(), calls,
                400, "{\"error\":{\"type\":\"resource_already_exists_exception\"}}")) {
            assertTrue(fixture.gateway.bulk(List.of(request(1L))).get(0).success());
            assertEquals(1, fixture.creations.get());
            assertEquals(1, calls.get());
        }
    }

    @Test
    void reportsIndexCheckFailureWithoutWritingOrParsingEmptyErrorBody() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (Fixture fixture = new Fixture(503, 200, "", new AtomicReference<>(), calls)) {
            PostSearchBulkResponseDTO result = fixture.gateway.bulk(List.of(request(1L))).get(0);
            assertFalse(result.success());
            assertEquals("ES 请求失败（HTTP 503）", result.errorReason());
            assertEquals(0, calls.get());
            assertEquals(0, fixture.creations.get());
        }
    }

    private static PostSearchBulkRequestDTO request(Long id) {
        return new PostSearchBulkRequestDTO(id, "p1", new edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchDocumentRequestDTO("p1", "u1", "校园\n测试", "life", 0, 0L, "2026-11-27T00:00:00Z", false));
    }

    private static final class Fixture implements AutoCloseable {
        private final HttpServer server;
        private final ElasticsearchPostClient gateway;
        private final AtomicInteger creations = new AtomicInteger();
        private final AtomicReference<String> indexDefinition = new AtomicReference<>();

        Fixture(int headStatus, int status, String response, AtomicReference<String> body,
                AtomicInteger calls) throws IOException {
            this(headStatus, status, response, body, calls, 200, "{}");
        }

        Fixture(int headStatus, int status, String response, AtomicReference<String> body,
                AtomicInteger calls, int createStatus, String createResponse) throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", (HttpExchange exchange) -> {
                try {
                    if ("HEAD".equals(exchange.getRequestMethod())) {
                        exchange.sendResponseHeaders(headStatus, -1);
                        return;
                    }
                    String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    boolean creating = "PUT".equals(exchange.getRequestMethod());
                    if (creating) {
                        creations.incrementAndGet();
                        indexDefinition.set(requestBody);
                    } else {
                        calls.incrementAndGet();
                        body.set(requestBody);
                    }
                    byte[] bytes = (creating ? createResponse : response).getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(creating ? createStatus : status, bytes.length == 0 ? -1 : bytes.length);
                    try (OutputStream output = exchange.getResponseBody()) {
                        output.write(bytes);
                    }
                } finally {
                    exchange.close();
                }
            });
            server.start();
            gateway = new ElasticsearchPostClient(java.net.http.HttpClient.newHttpClient(), URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                    "fixture", UUID.randomUUID().toString(), "campus-posts");
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
