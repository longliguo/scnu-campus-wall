package edu.scnu.campuswall.test;

import com.sun.net.httpserver.HttpExchange;
import com.alibaba.fastjson.JSON;
import com.sun.net.httpserver.HttpServer;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostSearchClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.domain.post.exception.SearchUnavailableException;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchHitResponseDTO;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.io.OutputStream;
import static org.junit.jupiter.api.Assertions.*;

class ElasticsearchPostSearchClientTest {
    @Test
    void rejectsHitWithoutDocumentId() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", (HttpExchange exchange) -> {
            try {
                byte[] body = "{\"hits\":{\"hits\":[{\"sort\":[0,0,\"2026-11-27T00:00:00Z\",\"p1\"]}]}}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream output = exchange.getResponseBody()) { output.write(body); }
            } finally { exchange.close(); }
        });
        server.start();
        try {
            ElasticsearchPostSearchClient client = new ElasticsearchPostSearchClient(java.net.http.HttpClient.newHttpClient(),
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()), "fixture", UUID.randomUUID().toString(), "campus-posts-search");
            assertThrows(SearchUnavailableException.class, () -> client.search(new PostSearchQueryRequestDTO("测试", null, null, 0L, 21, null)));
        } finally { server.stop(0); }
    }
    @Test
    void usesPhraseFiltersStableSortAndSearchAfterWithoutTotalCount() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/campus-posts-search/_search", (HttpExchange exchange) -> {
            try {
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                byte[] body = "{\"timed_out\":false,\"_shards\":{\"failed\":0},\"hits\":{\"hits\":[{\"_id\":\"p1\",\"sort\":[0,0,\"2026-11-27T00:00:00.123456Z\",\"p1\"]}]}}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200,body.length);
                try(OutputStream output=exchange.getResponseBody()){output.write(body);}
            } finally {exchange.close();}
        });
        server.start();
        try {
            ElasticsearchPostSearchClient gateway=
                    new ElasticsearchPostSearchClient(java.net.http.HttpClient.newHttpClient(), URI.create("http://127.0.0.1:"+server.getAddress().getPort()),
                    "fixture",UUID.randomUUID().toString(),"campus-posts-search");
            edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchCursorRequestDTO after = new edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchCursorRequestDTO(0, 0L, "2026-11-27T00:00:01Z", "p2");
            List<PostSearchHitResponseDTO> hits=
                    gateway.search(new PostSearchQueryRequestDTO("测试","life","u1",0L,21,after));
            assertEquals("p1",hits.get(0).postId());
            assertEquals("2026-11-27T00:00:00.123456Z",hits.get(0).time());
            JSONObject body=JSON.parseObject(requestBody.get());
            assertFalse(body.getBooleanValue("track_total_hits"));
            assertFalse(body.getBooleanValue("_source"));
            assertFalse(body.containsKey("from"));
            assertEquals(4,body.getJSONArray("sort").size());
            assertEquals(4,body.getJSONObject("query").getJSONObject("bool").getJSONArray("filter").size());
            assertEquals("[0,0,\"2026-11-27T00:00:01Z\",\"p2\"]", body.getJSONArray("search_after").toJSONString());
            assertEquals("{\"match_phrase\":{\"content\":\"测试\"}}", body.getJSONObject("query").getJSONObject("bool").getJSONArray("filter").getJSONObject(0).toJSONString());
            assertEquals(false, body.getJSONObject("query").getJSONObject("bool").getJSONArray("filter").getJSONObject(1).getJSONObject("term").getBoolean("removed"));
            assertEquals("desc", body.getJSONArray("sort").getJSONObject(0).getString("is_pinned"));
            assertEquals("strict_date_optional_time_nanos", body.getJSONArray("sort").getJSONObject(2).getJSONObject("create_time").getString("format"));
            gateway.search(new PostSearchQueryRequestDTO("测试", null, null, 40L, 21, null));
            JSONObject firstPage = JSON.parseObject(requestBody.get());
            assertEquals(40L, firstPage.getLongValue("from"));
            assertFalse(firstPage.containsKey("search_after"));
            assertEquals(2, firstPage.getJSONObject("query").getJSONObject("bool").getJSONArray("filter").size());
        } finally {server.stop(0);}
    }

    @Test
    void refusesPartialTimedOutResultsInsteadOfReturningAnEmptySuccess() throws Exception {
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",(HttpExchange exchange)->{
            try {
                byte[] body="{\"timed_out\":true,\"hits\":{\"hits\":[]}}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200,body.length);
                try(OutputStream output=exchange.getResponseBody()){output.write(body);}
            } finally {exchange.close();}
        });
        server.start();
        try {
            ElasticsearchPostSearchClient gateway=
                    new ElasticsearchPostSearchClient(java.net.http.HttpClient.newHttpClient(), URI.create("http://127.0.0.1:"+server.getAddress().getPort()),
                    "fixture",UUID.randomUUID().toString(),"campus-posts-search");
            assertThrows(SearchUnavailableException.class,()->gateway.search(
                    new PostSearchQueryRequestDTO("测试",null,null,0L,21,null)));
        } finally {server.stop(0);}
    }
    @Test
    void rejectsMissingOrInvalidSortValuesAsSearchUnavailable() throws Exception {
        AtomicReference<String> response = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", (HttpExchange exchange) -> {
            try {
                byte[] body = response.get().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream output = exchange.getResponseBody()) { output.write(body); }
            } finally { exchange.close(); }
        });
        server.start();
        try {
            ElasticsearchPostSearchClient client = new ElasticsearchPostSearchClient(
                    java.net.http.HttpClient.newHttpClient(), URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                    "fixture", UUID.randomUUID().toString(), "campus-posts-search");
            for (String sort : List.of("[null,0,\"2026-11-27T00:00:00Z\",\"p1\"]",
                    "[0,null,\"2026-11-27T00:00:00Z\",\"p1\"]", "[0,0,null,\"p1\"]",
                    "[0,0,\"invalid-time\",\"p1\"]", "[\"invalid\",0,\"2026-11-27T00:00:00Z\",\"p1\"]")) {
                response.set("{\"timed_out\":false,\"hits\":{\"hits\":[{\"_id\":\"p1\",\"sort\":" + sort + "}]}}");
                assertThrows(SearchUnavailableException.class, () -> client.search(
                        new PostSearchQueryRequestDTO("测试", null, null, 0L, 21, null)));
            }
        } finally { server.stop(0); }
    }}
