package edu.scnu.campuswall.test;

import com.sun.net.httpserver.HttpServer;
import edu.scnu.campuswall.infrastructure.gateway.ElasticsearchPostGateway;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchBulkRequestDTO;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchBulkResultDTO;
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

class PostSearchGatewayTest {
    @Test
    void preservesEveryTaskAndHandlesPartialBulkFailureWithoutLeakingResponse() throws Exception {
        AtomicReference<String> body = new AtomicReference<String>();
        AtomicInteger calls = new AtomicInteger();
        String privateMarker = UUID.randomUUID().toString();
        try (Fixture fixture = new Fixture(200, 200, """
                {"items":[{"index":{"_id":"p1","status":201}},
                {"index":{"_id":"p1","status":400,"error":{"reason":"%s"}}}]}
                """.formatted(privateMarker), body, calls)) {
            List<PostSearchBulkResultDTO> results = fixture.gateway.bulk(List.of(request(1L), request(2L)));
            assertEquals(2, results.size());
            assertTrue(results.get(0).success());
            assertFalse(results.get(1).success());
            assertEquals("ES 字段或请求格式错误", results.get(1).errorReason());
            assertFalse(results.toString().contains(privateMarker));
            assertEquals(4, body.get().lines().count());
            assertEquals(1, calls.get());
            assertTrue(body.get().endsWith("\n"));
        }
    }

    @Test
    void reportsAuthenticationFailureOnceWithoutRetry() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        try (Fixture fixture = new Fixture(200, 401, "{}", new AtomicReference<>(), calls)) {
            List<PostSearchBulkResultDTO> results = fixture.gateway.bulk(List.of(request(1L)));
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
                PostSearchBulkResultDTO result = fixture.gateway.bulk(List.of(request(1L))).get(0);
                assertFalse(result.success());
                assertEquals("ES 响应格式无效", result.errorReason());
            }
        }
    }

    @Test
    void reportsIndexInitializationFailureWithoutParsingEmptyErrorBody() throws Exception {
        try (Fixture fixture = new Fixture(404, 503, "", new AtomicReference<>(), new AtomicInteger())) {
            PostSearchBulkResultDTO result = fixture.gateway.bulk(List.of(request(1L))).get(0);
            assertFalse(result.success());
            assertEquals("ES 请求失败（HTTP 503）", result.errorReason());
        }
    }

    private static PostSearchBulkRequestDTO request(Long id) {
        return new PostSearchBulkRequestDTO(id, "p1", Map.of("content", "校园\n测试", "removed", false));
    }

    private static final class Fixture implements AutoCloseable {
        private final HttpServer server;
        private final ElasticsearchPostGateway gateway;

        Fixture(int headStatus, int status, String response, AtomicReference<String> body,
                AtomicInteger calls) throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                try {
                    if ("HEAD".equals(exchange.getRequestMethod())) {
                        exchange.sendResponseHeaders(headStatus, -1);
                        return;
                    }
                    calls.incrementAndGet();
                    body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                    byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
                    try (OutputStream output = exchange.getResponseBody()) {
                        output.write(bytes);
                    }
                } finally {
                    exchange.close();
                }
            });
            server.start();
            gateway = new ElasticsearchPostGateway(URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                    "fixture", UUID.randomUUID().toString(), "campus-posts");
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
