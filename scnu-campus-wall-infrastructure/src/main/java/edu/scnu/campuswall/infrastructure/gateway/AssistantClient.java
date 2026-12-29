package edu.scnu.campuswall.infrastructure.gateway;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.types.exception.BusinessException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 仅处理助手服务的 HTTP 和流式协议，错误信息不包含上游内容。
 *
 * @author llg
 * @since 2026/12/16
 */
@Component
public class AssistantClient {
    private static final String COMPLETIONS = "/v1/chat/completions";
    private static final int MAX_WELCOME_BYTES = 4096;
    private static final int MAX_WELCOME_LENGTH = 200;
    private static final int MAX_ANSWER_LENGTH = 16000;
    private static final int MAX_LINE_LENGTH = 128 * 1024;
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final long MAX_STREAM_NANOS = Duration.ofSeconds(90).toNanos();
    private final boolean allowHttp;

    public AssistantClient(Environment environment) {
        allowHttp = environment.matchesProfiles("local & !prod");
    }

    public String welcome(String endpoint, String key) {
        if (!endpoint.endsWith(COMPLETIONS)) {
            throw unavailable();
        }
        String address = endpoint.substring(0, endpoint.length() - COMPLETIONS.length()) + "/openapi/v1/assistant";
        try {
            HttpURLConnection connection = connection(address, key);
            try {
                connection.setRequestMethod("GET");
                connection.setRequestProperty("X-Campus-User", "campus-wall");
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw unavailable();
                }
                try (InputStream stream = connection.getInputStream()) {
                    byte[] bytes = stream.readNBytes(MAX_WELCOME_BYTES + 1);
                    if (bytes.length > MAX_WELCOME_BYTES) {
                        throw unavailable();
                    }
                    JSONObject response = JSON.parseObject(new String(bytes, StandardCharsets.UTF_8));
                    if (response == null || !(response.get("welcome") instanceof String text)
                            || text.isBlank() || text.length() > MAX_WELCOME_LENGTH) {
                        throw unavailable();
                    }
                    return text;
                }
            } finally {
                connection.disconnect();
            }
        } catch (IOException | JSONException error) {
            throw unavailable();
        }
    }

    public String complete(String endpoint, String key, List<Map<String, String>> messages, Consumer<String> output) {
        String body = JSON.toJSONString(Map.of("messages", messages, "stream", true));
        try {
            HttpURLConnection connection = connection(endpoint, key);
            try {
                connection.setDoOutput(true);
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json");
                try (OutputStream stream = connection.getOutputStream()) {
                    stream.write(body.getBytes(StandardCharsets.UTF_8));
                }
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                    throw unavailable();
                }
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8.newDecoder()))) {
                    return stream(reader, output);
                }
            } finally {
                connection.disconnect();
            }
        } catch (IOException | JSONException error) {
            throw unavailable();
        }
    }

    /** 保存时和实际连接前均检查，避免切换部署环境后旧地址仍明文传输问答。 */
    public URI requireEndpoint(String address) {
        URI uri;
        try {
            uri = URI.create(address);
        } catch (IllegalArgumentException error) {
            throw BusinessException.invalid("助手接口地址格式错误");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !(allowHttp && "http".equalsIgnoreCase(uri.getScheme()))) {
            throw BusinessException.invalid("当前环境的助手接口必须使用 HTTPS");
        }
        return uri;
    }

    private HttpURLConnection connection(String address, String key) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) requireEndpoint(address).toURL().openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Authorization", "Bearer " + key);
        return connection;
    }

    private String stream(BufferedReader reader, Consumer<String> output) throws IOException {
        StringBuilder answer = new StringBuilder();
        long start = System.nanoTime();
        while (true) {
            String line = readLine(reader, start);
            if (!line.startsWith("data:")) {
                continue;
            }
            String data = line.substring(5).trim();
            if ("[DONE]".equals(data)) {
                if (answer.toString().isBlank()) {
                    throw unavailable();
                }
                return answer.toString();
            }
            JSONObject event = JSON.parseObject(data);
            if (event == null || event.get("error") != null
                    || !(event.get("choices") instanceof JSONArray choices)) {
                throw unavailable();
            }
            if (choices.isEmpty()) {
                continue;
            }
            // 截断、过滤等异常结束也可能跟随 [DONE]，不能将前面的片段存为完整回答。
            if (choices.size() != 1 || !(choices.get(0) instanceof JSONObject choice)
                    || !(choice.get("delta") instanceof JSONObject delta)
                    || (choice.get("finish_reason") != null && !"stop".equals(choice.get("finish_reason")))
                    || (delta.get("content") != null && !(delta.get("content") instanceof String))) {
                throw unavailable();
            }
            if (delta.get("content") instanceof String text && !text.isEmpty()) {
                if (text.length() > MAX_ANSWER_LENGTH - answer.length()) {
                    throw unavailable();
                }
                answer.append(text);
                output.accept(text);
            }
        }
    }

    /** 在解析前限制单行长度，避免上游长时间不换行时无界缓冲。 */
    private String readLine(BufferedReader reader, long start) throws IOException {
        StringBuilder line = new StringBuilder();
        while (System.nanoTime() - start <= MAX_STREAM_NANOS) {
            int value = reader.read();
            if (value < 0 && line.isEmpty()) {
                throw unavailable();
            }
            if (value < 0 || value == '\n' || value == '\r') {
                return line.toString();
            }
            if (line.length() >= MAX_LINE_LENGTH) {
                throw unavailable();
            }
            line.append((char) value);
        }
        throw unavailable();
    }

    private BusinessException unavailable() {
        return BusinessException.invalid("助手服务未能完成回答，请稍后重试");
    }
}
