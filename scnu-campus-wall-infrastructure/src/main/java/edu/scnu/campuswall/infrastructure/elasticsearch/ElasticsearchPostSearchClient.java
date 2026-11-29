package edu.scnu.campuswall.infrastructure.elasticsearch;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchHitResponseDTO;
import edu.scnu.campuswall.domain.post.exception.SearchUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Qualifier;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchBodyRequestDTO;
import java.util.List;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchBodyRequestDTO.*;

/** 关键词只在 ES 匹配，不统计精确总数，不执行 SQL 全文回退。 */
@Component
public class ElasticsearchPostSearchClient {
    private final URI endpoint;
    private final String authorization;
    private final String index;
    private final HttpClient http;

    public ElasticsearchPostSearchClient(@Qualifier("elasticsearchHttpClient") HttpClient http, @Value("${campus.elasticsearch.endpoint}") URI endpoint,
                                         @Value("${campus.elasticsearch.user}") String user,
                                         @Value("${campus.elasticsearch.password}") String password,
                                         @Value("${campus.elasticsearch.index:campus-posts-search}") String index) {
        this.http = http;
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
        } catch (JSONException | NumberFormatException error) {
            throw new SearchUnavailableException("帖子搜索响应无效");
        }
    }

    private String body(PostSearchQueryRequestDTO query) {
        List<FilterDTO> filters = new ArrayList<FilterDTO>();
        filters.add(new FilterDTO(new ContentDTO(query.keyword()), null));
        filters.add(new FilterDTO(null, new TermDTO(false, null, null)));
        if (query.category() != null) {
            filters.add(new FilterDTO(null, new TermDTO(null, query.category(), null)));
        }
        if (query.author() != null) {
            filters.add(new FilterDTO(null, new TermDTO(null, null, query.author())));
        }
        SearchAfterDTO after = query.after() == null ? null : new SearchAfterDTO(
                query.after().priority(), query.after().rank(), query.after().time(), query.after().id());
        PostSearchBodyRequestDTO body = new PostSearchBodyRequestDTO(query.limit(), false, false, "3s",
                new QueryDTO(new BoolDTO(filters)), List.of(
                    new SortDTO("desc", null, null, null), new SortDTO(null, "desc", null, null),
                    new SortDTO(null, null, new TimeSortDTO("desc", "strict_date_optional_time_nanos"), null),
                    new SortDTO(null, null, null, "desc")),
                after == null ? query.offset() : null, after);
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
            if (sort == null || sort.size() != 4 || hit.getString("_id") == null || !hit.getString("_id").equals(sort.getString(3))) {
                throw new SearchUnavailableException("帖子搜索响应无效");
            }
            if (sort.getInteger(0) == null || sort.getLong(1) == null || sort.getString(2) == null) {
                throw new SearchUnavailableException("帖子搜索响应无效");
            }
            try {
                Instant.parse(sort.getString(2));
            } catch (DateTimeParseException error) {
                throw new SearchUnavailableException("帖子搜索响应无效");
            }
            result.add(new PostSearchHitResponseDTO(hit.getString("_id"), sort.getInteger(0),
                    sort.getLong(1), sort.getString(2)));
        }
        return result;
    }
}
