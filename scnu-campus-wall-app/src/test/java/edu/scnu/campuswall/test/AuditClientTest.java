package edu.scnu.campuswall.test;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import edu.scnu.campuswall.infrastructure.gateway.QwenAuditClient;
import edu.scnu.campuswall.infrastructure.aliyun.AliyunContentSafetyClient;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.net.ssl.SSLSession;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** HTTP层替身确保测试不会向付费服务发送内容。 */
class AuditClientTest {

    @Test
    void unknownMissingOrMalformedLabelsKeepSafeRejection() throws Exception {
        HttpClient http = mock(HttpClient.class);
        edu.scnu.campuswall.infrastructure.adapter.port.AliyunContentSafetyPort port =
                new edu.scnu.campuswall.infrastructure.adapter.port.AliyunContentSafetyPort(aliyun(http), mock(edu.scnu.campuswall.domain.post.service.IMediaService.class));
        edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit = new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity(
                "audit", "POST", "user", "text", "[]", "[]", "PROCESSING", "", "post", 2, "hash", Instant.EPOCH, Instant.EPOCH);
        for (Map<String, ?> data : List.<Map<String, ?>>of(Map.of("RiskLevel", "high"),
                Map.of("RiskLevel", "high", "Result", List.of(Map.of("Label", "private-unknown", "Description", "private-text"))),
                Map.of("RiskLevel", "high", "Result", List.of("invalid", Map.of("Label", 1))),
                Map.of("RiskLevel", "high", "Result", Map.of("Label", "pt_to_sites")))) {
            respond(http, 200, JSON.toJSONString(Map.of("Code", 200, "Data", data)));
            edu.scnu.campuswall.domain.audit.model.valobj.AuditResultVO result = port.check(audit);
            assertEquals(edu.scnu.campuswall.domain.audit.model.valobj.AuditDecisionEnumVO.REJECTED, result.decision());
            assertEquals("内容不符合发布规范", result.reason());
        }
    }

    @Test
    void aliyunLabelsBecomeShortReasonsWithoutLeakingProviderDetails() throws Exception {
        HttpClient http = mock(HttpClient.class);
        respond(http, 200, JSON.toJSONString(Map.of("Code", 200, "Data", Map.of("RiskLevel", "high", "Result", List.of(
                Map.of("Label", "pt_to_sites", "Description", "private-provider-text", "Confidence", 100),
                Map.of("Label", "pt_to_contact", "Confidence", 100),
                Map.of("Label", "pt_to_sites", "Confidence", 100),
                Map.of("Label", "private-unknown-label", "Description", "private-original-content"))))));
        edu.scnu.campuswall.infrastructure.adapter.port.AliyunContentSafetyPort port =
                new edu.scnu.campuswall.infrastructure.adapter.port.AliyunContentSafetyPort(aliyun(http), mock(edu.scnu.campuswall.domain.post.service.IMediaService.class));
        edu.scnu.campuswall.domain.audit.model.entity.AuditEntity audit = new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity(
                "audit", "POST", "user", "text", "[]", "[]", "PROCESSING", "", "post", 2, "hash", Instant.EPOCH, Instant.EPOCH);
        assertEquals("疑似站外引流、疑似广告引流", port.check(audit).reason());
    }

    @Test
    void qwenRequiresCompleteStrictResultAndRefusesMalformedResponses() throws Exception {
        HttpClient http = mock(HttpClient.class);
        QwenAuditClient client = qwen(http);
        for (String decision : List.of("PASS", "REVIEW", "BLOCK")) {
            respond(http, 200, envelope("stop", JSON.toJSONString(Map.of("decision", decision))));
            assertEquals(decision, client.check("POST", "校园内容"));
        }
        for (String body : List.of("{}", "not json", envelope("length", "{\"decision\":\"PASS\"}"),
                envelope("stop", "{\"decision\":\"APPROVED\"}"), envelope("stop", "{}"),
                envelope("stop", "{\"decision\":\"PASS\",\"extra\":true}"))) {
            respond(http, 200, body);
            assertEquals("UNAVAILABLE", client.check("POST", "校园内容"));
        }
        respond(http, 429, "private remote response");
        assertEquals("UNAVAILABLE", client.check("POST", "校园内容"));
    }

    @Test
    void missingConfigurationNeverSendsAndNetworkFailureDoesNotPass() throws Exception {
        HttpClient http = mock(HttpClient.class);
        assertEquals("UNAVAILABLE", new QwenAuditClient(http, URI.create("https://example.invalid"), "", "").check("POST", "text"));
        verifyNoInteractions(http);
        when(http.send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenThrow(new IOException("private remote response"));
        assertEquals("UNAVAILABLE", qwen(http).check("POST", "text"));
        assertEquals("UNAVAILABLE", aliyun(http).checkText("POST", "text").suggestion());
        assertThrows(IllegalArgumentException.class,
                () -> new QwenAuditClient(http, URI.create("http://example.invalid"), "", ""));
    }

    @Test
    void interruptionIsPreservedForWorkerShutdown() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenThrow(new InterruptedException());
        try {
            assertEquals("UNAVAILABLE", qwen(http).check("POST", "text"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }



    @Test
    void aliyunMapsRisksAndRejectsInvalidOrMissingResults() throws Exception {
        HttpClient http = mock(HttpClient.class);
        AliyunContentSafetyClient client = aliyun(http);
        for (String risk : List.of("none", "low", "medium", "high")) {
            respond(http, 200, JSON.toJSONString(Map.of("Code", 200, "Data", Map.of("RiskLevel", risk))));
            assertEquals("none".equals(risk) ? "Pass" : "high".equals(risk) ? "Block" : "Review", client.checkText("POST", "text").suggestion());
        }
        for (String body : List.of("{}", "not json", "{\"Code\":200,\"Data\":{}}", "{\"Code\":500,\"Data\":{\"RiskLevel\":\"none\"}}")) {
            respond(http, 200, body);
            assertEquals("UNAVAILABLE", client.checkText("POST", "text").suggestion());
        }
    }
    @Test
    void aliyunDoesNotTruncateLongTextOrCallWhenUnconfigured() throws Exception {
        HttpClient http = mock(HttpClient.class);
        assertEquals("UNAVAILABLE", aliyun(http).checkText("POST", "文".repeat(601)).suggestion());
        assertEquals("UNAVAILABLE", new AliyunContentSafetyClient(http, "", "", "cn-shanghai").checkText("POST", "text").suggestion());
        assertEquals("UNAVAILABLE", aliyun(http).checkImage(new byte[0]).suggestion());
        verifyNoInteractions(http);
    }
    @Test
    void aliyunUploadsPrivateImageBeforeBaselineDetectionAndStopsOnUploadFailure() throws Exception {
        HttpClient http = mock(HttpClient.class);
        String token = JSON.toJSONString(Map.of("Code", 200, "Data", Map.of("AccessKeyId", "fixture",
                "AccessKeySecret", "fixture", "SecurityToken", "fixture", "OssInternetEndPoint", "oss-cn-shanghai.aliyuncs.com",
                "BucketName", "fixture-bucket", "FileNamePrefix", "audit/")));
        when(http.send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(new Response(200, token), new Response(200, ""),
                        new Response(200, "{\"Code\":200,\"Data\":{\"RiskLevel\":\"none\"}}"));
        assertEquals("Pass", aliyun(http).checkImage(new byte[16]).suggestion());
        ArgumentCaptor<HttpRequest> requests = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http, times(3)).send(requests.capture(), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any());
        List<HttpRequest> sent = requests.getAllValues();
        assertTrue(requestBody(sent.get(0)).contains("Action=DescribeUploadToken"));
        assertEquals("PUT", sent.get(1).method());
        assertEquals("fixture-bucket.oss-cn-shanghai.aliyuncs.com", sent.get(1).uri().getHost());
        assertEquals("https", sent.get(1).uri().getScheme());
        assertEquals("fixture", sent.get(1).headers().firstValue("x-oss-security-token").orElseThrow());
        assertTrue(sent.get(1).headers().firstValue("Authorization").orElseThrow().startsWith("OSS fixture:"));
        String detection = java.net.URLDecoder.decode(requestBody(sent.get(2)), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(detection.contains("Action=ImageModeration"));
        assertTrue(detection.contains("Service=baselineCheck"));
        assertTrue(detection.contains("ossBucketName"));
        reset(http);
        when(http.send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(new Response(200, token), new Response(403, "private response"));
        assertEquals("UNAVAILABLE", aliyun(http).checkImage(new byte[16]).suggestion());
        verify(http, times(2)).send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any());
    }
    @Test
    void auditLogsContainSummaryWithoutSensitivePayload() throws Exception {
        for (Class<?> type : List.of(QwenAuditClient.class, AliyunContentSafetyClient.class)) {
            ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(type);
            ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender =
                    new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
            appender.start();
            logger.addAppender(appender);
            try {
                HttpClient http = mock(HttpClient.class);
                respond(http, 200, type == QwenAuditClient.class
                        ? envelope("stop", "{\"decision\":\"PASS\"}")
                        : "{\"Code\":200,\"Data\":{\"RiskLevel\":\"none\"}}");
                if (type == QwenAuditClient.class) qwen(http).check("POST", "private-content");
                else aliyun(http).checkText("POST", "private-content");
                respond(http, 429, "private-response");
                if (type == QwenAuditClient.class) qwen(http).check("POST", "private-content");
                else aliyun(http).checkText("POST", "private-content");
                String logs = appender.list.stream().map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                        .collect(java.util.stream.Collectors.joining("\n"));
                assertTrue(logs.contains("result="), logs);
                assertTrue(logs.contains("429"), logs);
                assertTrue(logs.contains("elapsedMs="), logs);
                assertFalse(logs.contains("private-"));
                assertFalse(logs.contains("fixture"));
            } finally {
                logger.detachAppender(appender);
                appender.stop();
            }
        }
    }

    @Test
    void qwenSendsTextAndEveryImageInOneMultimodalRequest() throws Exception {
        HttpClient http = mock(HttpClient.class);
        respond(http, 200, envelope("stop", "{\"decision\":\"PASS\"}"));
        assertEquals("PASS", qwen(http).check("POST", "校园内容",
                List.of("data:image/png;base64,AQ==", "data:image/jpeg;base64,Ag==")));
        ArgumentCaptor<HttpRequest> request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).send(request.capture(), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any());
        JSONObject body = JSON.parseObject(requestBody(request.getValue()));
        com.alibaba.fastjson.JSONArray content = body.getJSONArray("messages").getJSONObject(1).getJSONArray("content");
        assertEquals(3, content.size());
        assertEquals("text", content.getJSONObject(0).getString("type"));
        assertEquals("data:image/png;base64,AQ==", content.getJSONObject(1).getJSONObject("image_url").getString("url"));
        assertEquals("data:image/jpeg;base64,Ag==", content.getJSONObject(2).getJSONObject("image_url").getString("url"));
    }

    private static String requestBody(HttpRequest request) {
        java.util.concurrent.CompletableFuture<String> result = new java.util.concurrent.CompletableFuture<String>();
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        request.bodyPublisher().orElseThrow().subscribe(new java.util.concurrent.Flow.Subscriber<java.nio.ByteBuffer>() {
            @Override public void onSubscribe(java.util.concurrent.Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
            @Override public void onNext(java.nio.ByteBuffer buffer) { byte[] bytes = new byte[buffer.remaining()]; buffer.get(bytes); output.writeBytes(bytes); }
            @Override public void onError(Throwable failure) { result.completeExceptionally(failure); }
            @Override public void onComplete() { result.complete(output.toString(java.nio.charset.StandardCharsets.UTF_8)); }
        });
        return result.join();
    }
    private static QwenAuditClient qwen(HttpClient http) {
        return new QwenAuditClient(http, URI.create("https://example.invalid/audit"), "fixture", "fixture-model");
    }
    private static AliyunContentSafetyClient aliyun(HttpClient http) {
        return new AliyunContentSafetyClient(http, "fixture", "fixture", "cn-shanghai",
                Clock.fixed(Instant.parse("2026-12-04T00:00:00Z"), ZoneOffset.UTC));
    }
    private static String envelope(String finish, String content) {
        return JSON.toJSONString(Map.of("choices", List.of(Map.of("finish_reason", finish, "message", Map.of("content", content)))));
    }
    private static void respond(HttpClient http, int status, String body) throws Exception {
        when(http.send(any(HttpRequest.class), org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<String>>any()))
                .thenReturn(new Response(status, body));
    }
    private record Response(int statusCode, String body) implements HttpResponse<String> {
        @Override public HttpRequest request() { return HttpRequest.newBuilder(URI.create("https://example.invalid")).build(); }
        @Override public Optional<HttpResponse<String>> previousResponse() { return Optional.empty(); }
        @Override public HttpHeaders headers() { return HttpHeaders.of(Map.of(), (String name, String value) -> true); }
        @Override public Optional<SSLSession> sslSession() { return Optional.empty(); }
        @Override public URI uri() { return request().uri(); }
        @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    }
}
