package edu.scnu.campuswall.infrastructure.gateway;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchBulkRequestDTO;
import edu.scnu.campuswall.infrastructure.gateway.dto.PostSearchBulkResultDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.io.InputStream;

/** 使用现有 Java HTTP/JSON 依赖调用 ES 8 Bulk API，不执行失败重试。 */
@Component
@Profile("local")
public class ElasticsearchPostGateway {
    private static final Logger LOGGER = LoggerFactory.getLogger(ElasticsearchPostGateway.class);
    private final String index;

    private final URI endpoint;
    private final String authorization;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(3)).build();

    public ElasticsearchPostGateway(@Value("${campus.elasticsearch.endpoint}") URI endpoint,
                                    @Value("${campus.elasticsearch.user}") String user,
                                    @Value("${campus.elasticsearch.password}") String password,
                                    @Value("${campus.elasticsearch.index:campus-posts-search}") String index) {
        this.endpoint = endpoint;
        this.index = index;
        this.authorization = "Basic " + Base64.getEncoder().encodeToString(
                (user + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    public List<PostSearchBulkResultDTO> bulk(List<PostSearchBulkRequestDTO> requests) {
        if (requests.isEmpty()) {
            return List.of();
        }
        try {
            String indexError = ensureIndex();
            if (!indexError.isEmpty()) {
                return failed(requests, indexError);
            }
            HttpResponse<String> response = send("POST", "/" + index + "/_bulk", bulkBody(requests));
            if (response.statusCode() != 200) {
                return failed(requests, errorReason(response.statusCode()));
            }
            return parseResults(requests, response.body());
        } catch (HttpTimeoutException error) {
            LOGGER.error("帖子搜索同步超时，任务数={}", requests.size(), error);
            return failed(requests, "ES 请求超时，结果未确认");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            LOGGER.error("帖子搜索同步中断，任务数={}", requests.size(), error);
            return failed(requests, "ES 请求中断");
        } catch (IOException error) {
            LOGGER.error("帖子搜索同步连接失败，任务数={}", requests.size(), error);
            return failed(requests, "ES 连接失败");
        } catch (JSONException error) {
            // 解析异常可能带原始响应，日志不输出异常对象或远端正文。
            LOGGER.error("帖子搜索同步响应格式无效，任务数={}", requests.size());
            return failed(requests, "ES 响应格式无效");
        }
    }

    private String ensureIndex() throws IOException, InterruptedException {
        HttpResponse<String> response = send("HEAD", "/" + index, null);
        if (response.statusCode() == 200) {
            return "";
        }
        if (response.statusCode() != 404) {
            return errorReason(response.statusCode());
        }
        try (InputStream mapping = getClass().getClassLoader().getResourceAsStream("elasticsearch/post-index.json")) {
            if (mapping == null) {
                throw new IOException("搜索索引定义缺失");
            }
            response = send("PUT", "/" + index, new String(mapping.readAllBytes(), StandardCharsets.UTF_8));
        }
        if (response.statusCode() == 200) {
            return "";
        }
        if (response.statusCode() == 400) {
            JSONObject root = JSON.parseObject(response.body());
            JSONObject error = root == null ? null : root.getJSONObject("error");
            if (error != null && "resource_already_exists_exception".equals(error.getString("type"))) {
                return "";
            }
        }
        return errorReason(response.statusCode());
    }

    private HttpResponse<String> send(String method, String path, String body)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(endpoint.resolve(path)).timeout(Duration.ofSeconds(60))
                .header("Authorization", authorization)
                .header("Content-Type", path.endsWith("_bulk") ? "application/x-ndjson" : "application/json")
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String bulkBody(List<PostSearchBulkRequestDTO> requests) {
        StringBuilder body = new StringBuilder();
        for (PostSearchBulkRequestDTO request : requests) {
            body.append(JSON.toJSONString(Map.of("index", Map.of("_id", request.postId())))).append('\n');
            body.append(JSON.toJSONString(request.document())).append('\n');
        }
        return body.toString();
    }

    private List<PostSearchBulkResultDTO> parseResults(List<PostSearchBulkRequestDTO> requests, String body) {
        JSONObject root = JSON.parseObject(body);
        JSONArray items = root == null ? null : root.getJSONArray("items");
        if (items == null || items.size() != requests.size()) {
            return failed(requests, "ES 响应格式无效");
        }
        ArrayList<PostSearchBulkResultDTO> results = new ArrayList<PostSearchBulkResultDTO>(requests.size());
        for (int index = 0; index < requests.size(); index++) {
            JSONObject entry = items.getJSONObject(index);
            JSONObject item = entry == null ? null : entry.getJSONObject("index");
            if (item == null || !item.containsKey("status")
                    || !requests.get(index).postId().equals(item.getString("_id"))) {
                return failed(requests, "ES 响应格式无效");
            }
            int status = item.getIntValue("status");
            boolean success = status >= 200 && status < 300 && !item.containsKey("error");
            results.add(new PostSearchBulkResultDTO(requests.get(index).taskId(), success,
                    success ? "" : errorReason(status)));
        }
        return results;
    }

    private List<PostSearchBulkResultDTO> failed(List<PostSearchBulkRequestDTO> requests, String reason) {
        return requests.stream().map(request -> new PostSearchBulkResultDTO(request.taskId(), false, reason)).toList();
    }

    private String errorReason(int status) {
        return switch (status) {
            case 400 -> "ES 字段或请求格式错误";
            case 401 -> "ES 认证失败";
            case 403 -> "ES 权限不足";
            case 429 -> "ES 请求被限流";
            default -> "ES 请求失败（HTTP " + status + "）";
        };
    }
}
