package edu.scnu.campuswall.test;

import com.sun.net.httpserver.HttpExchange;
import com.alibaba.fastjson.JSON;
import com.sun.net.httpserver.HttpServer;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.infrastructure.gateway.ElasticsearchPostSearchGateway;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.types.exception.SearchUnavailableException;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchHitResponseDTO;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.io.OutputStream;
import static org.junit.jupiter.api.Assertions.*;

class PostSearchReadGatewayTest {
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
            ElasticsearchPostSearchGateway gateway=
                    new ElasticsearchPostSearchGateway(URI.create("http://127.0.0.1:"+server.getAddress().getPort()),
                    "fixture",UUID.randomUUID().toString(),"campus-posts-search");
            List<Object> after=List.<Object>of(0,0L,"2026-11-27T00:00:01Z","p2");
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
            assertEquals("p2",body.getJSONArray("search_after").getString(3));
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
            ElasticsearchPostSearchGateway gateway=
                    new ElasticsearchPostSearchGateway(URI.create("http://127.0.0.1:"+server.getAddress().getPort()),
                    "fixture",UUID.randomUUID().toString(),"campus-posts-search");
            assertThrows(SearchUnavailableException.class,()->gateway.search(
                    new PostSearchQueryRequestDTO("测试",null,null,0L,21,List.of())));
        } finally {server.stop(0);}
    }
}
