package edu.scnu.campuswall.infrastructure.gateway;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchHitResponseDTO;
import edu.scnu.campuswall.types.exception.SearchUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 关键词只在 ES 匹配，不统计精确总数，不执行 SQL 全文回退。 */
@Component
@Profile("local")
public class ElasticsearchPostSearchGateway {
    private final URI endpoint;
    private final String authorization;
    private final String index;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(3)).build();

    public ElasticsearchPostSearchGateway(@Value("${campus.elasticsearch.endpoint}") URI endpoint,
                                         @Value("${campus.elasticsearch.user}") String user,
                                         @Value("${campus.elasticsearch.password}") String password,
                                         @Value("${campus.elasticsearch.index:campus-posts-search}") String index) {
        this.endpoint = endpoint;
        this.index = index;
        this.authorization = "Basic " + Base64.getEncoder().encodeToString(
                (user + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    public List<PostSearchHitResponseDTO> search(PostSearchQueryRequestDTO query) {
        HttpRequest request = HttpRequest.newBuilder(endpoint.resolve("/" + index + "/_search"))
                .timeout(Duration.ofSeconds(4)).header("Authorization", authorization)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body(query))).build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new SearchUnavailableException("帖子搜索暂不可用，请稍后重试");
            }
            return hits(response.body());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new SearchUnavailableException("帖子搜索被中断", error);
        } catch (IOException error) {
            throw new SearchUnavailableException("帖子搜索连接失败", error);
        } catch (JSONException error) {
            throw new SearchUnavailableException("帖子搜索响应无效");
        }
    }

    private String body(PostSearchQueryRequestDTO query) {
        ArrayList<Map<String, Object>> filters = new ArrayList<Map<String, Object>>();
        filters.add(Map.of("match_phrase", Map.of("content", query.keyword())));
        filters.add(Map.of("term", Map.of("removed", false)));
        if (query.category() != null) {
            filters.add(Map.of("term", Map.of("category", query.category())));
        }
        if (query.author() != null) {
            filters.add(Map.of("term", Map.of("author_id", query.author())));
        }
        LinkedHashMap<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("size", query.limit());
        body.put("_source", false);
        body.put("track_total_hits", false);
        body.put("timeout", "3s");
        body.put("query", Map.of("bool", Map.of("filter", filters)));
        body.put("sort", List.of(Map.of("is_pinned", "desc"), Map.of("pin_order", "desc"),
                Map.of("create_time", Map.of("order", "desc", "format", "strict_date_optional_time_nanos")),
                Map.of("post_id", "desc")));
        if (query.after().isEmpty()) {
            body.put("from", query.offset());
        } else {
            body.put("search_after", query.after());
        }
        return JSON.toJSONString(body);
    }

    private List<PostSearchHitResponseDTO> hits(String body) {
        JSONObject root = JSON.parseObject(body);
        if (root == null || root.getBooleanValue("timed_out") || root.getJSONObject("hits") == null) {
            throw new SearchUnavailableException("帖子搜索未能完整返回结果");
        }
        JSONObject shards = root.getJSONObject("_shards");
        if (shards != null && shards.getIntValue("failed") != 0) {
            throw new SearchUnavailableException("帖子搜索未能完整返回结果");
        }
        JSONArray hits = root.getJSONObject("hits").getJSONArray("hits");
        if (hits == null) {
            throw new SearchUnavailableException("帖子搜索响应无效");
        }
        ArrayList<PostSearchHitResponseDTO> result = new ArrayList<PostSearchHitResponseDTO>(hits.size());
        for (int index = 0; index < hits.size(); index++) {
            JSONObject hit = hits.getJSONObject(index);
            JSONArray sort = hit == null ? null : hit.getJSONArray("sort");
            if (sort == null || sort.size() != 4 || !hit.getString("_id").equals(sort.getString(3))) {
                throw new SearchUnavailableException("帖子搜索响应无效");
            }
            result.add(new PostSearchHitResponseDTO(hit.getString("_id"), sort.getInteger(0),
                    sort.getLong(1), sort.getString(2)));
        }
        return result;
    }
}
