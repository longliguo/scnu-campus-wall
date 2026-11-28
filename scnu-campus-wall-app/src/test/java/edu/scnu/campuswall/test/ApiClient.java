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
    private final ObjectMapper json = new ObjectMapper();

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

    String login(String account) throws Exception {
        return call("POST", "/dev/sessions", null, "{\"account\":\"" + account + "\"}", 200)
                .path("token").asText();
    }

    @Override
    public void close() {
        context.close();
    }
}
