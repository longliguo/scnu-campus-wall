package edu.scnu.campuswall.test.support;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

/** 后端由调用方持有；本类仅启动并清理本次前端和浏览器测试进程。 */
public final class AdminBrowserRunner {
    private AdminBrowserRunner() { }

    public static void main(String[] args) throws Exception {
        run(0, "fixture", "", List.of("test/audit.browser.mjs", "test/lists.browser.mjs"));
    }

    public static void run(int apiPort, String username, String password, List<String> scripts) throws Exception {
        run(apiPort, username, password, scripts, Map.of());
    }

    public static void run(int apiPort, String username, String password, List<String> scripts,
            Map<String, String> testData) throws Exception {
        File directory = new File("scnu-campus-wall-frontend-admin");
        String origin = "http://127.0.0.1:5178";
        ProcessBuilder development = new ProcessBuilder("node", "node_modules/vite/bin/vite.js", "--host", "127.0.0.1",
                "--port", "5178", "--strictPort", "--bypass-lock").directory(directory);
        development.environment().put("CAMPUS_ADMIN_API_TARGET", "http://127.0.0.1:" + apiPort);
        development.redirectErrorStream(true).redirectOutput(new File("log/admin-browser-vite.log"));
        Process server = development.start();
        try {
            HttpClient probe = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
            boolean ready = false;
            for (int attempt = 0; attempt < 60; attempt++) {
                if (!server.isAlive()) throw new IllegalStateException("页面测试服务启动失败，见log/admin-browser-vite.log");
                try {
                    ready = probe.send(HttpRequest.newBuilder(URI.create(origin)).timeout(Duration.ofSeconds(1))
                            .GET().build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
                } catch (java.io.IOException unavailable) {
                    ready = false;
                }
                if (ready) break;
                Thread.sleep(500);
            }
            assertTrue(ready, "页面测试服务就绪");
            for (String script : scripts) {
                ProcessBuilder browser = new ProcessBuilder("node", script).directory(directory);
                browser.environment().put("TEST_ORIGIN", origin);
                browser.environment().put("ADMIN_TEST_URL", origin);
                browser.environment().put("ADMIN_TEST_USERNAME", username);
                browser.environment().put("ADMIN_TEST_PASSWORD", password);
                browser.environment().putAll(testData);
                browser.inheritIO();
                Process check = browser.start();
                try {
                    assertTrue(check.waitFor(180, TimeUnit.SECONDS), "浏览器测试超时：" + script);
                    assertEquals(0, check.exitValue(), "浏览器回归：" + script);
                } finally {
                    if (check.isAlive()) check.destroyForcibly();
                }
            }
        } finally {
            server.destroy();
            if (!server.waitFor(5, TimeUnit.SECONDS)) server.destroyForcibly();
        }
    }
}
