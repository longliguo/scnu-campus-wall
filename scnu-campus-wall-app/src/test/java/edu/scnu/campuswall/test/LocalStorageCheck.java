package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.ElasticsearchPostSearchClient;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchBulkRequestDTO;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchDocumentRequestDTO;
import edu.scnu.campuswall.infrastructure.elasticsearch.dto.PostSearchQueryRequestDTO;
import edu.scnu.campuswall.infrastructure.minio.MinioObjectStorage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ConfigurableApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

/** 本机真实服务探测，远端资源使用独立随机名称并在finally中清理。 */
final class LocalStorageCheck {
    private LocalStorageCheck() { }

    static void search(ConfigurableApplicationContext context) throws Exception {
        URI endpoint = URI.create(context.getEnvironment().getRequiredProperty("campus.elasticsearch.endpoint"));
        assertTrue(List.of("127.0.0.1", "localhost").contains(endpoint.getHost()), "仅允许本机服务");
        String user = context.getEnvironment().getRequiredProperty("campus.elasticsearch.user");
        String password = context.getEnvironment().getRequiredProperty("campus.elasticsearch.password");
        String authorization = "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
        HttpClient http = HttpClient.newHttpClient();
        String index = "admin-check-" + UUID.randomUUID();
        ElasticsearchPostClient writer = new ElasticsearchPostClient(http, endpoint, user, password, index);
        ElasticsearchPostSearchClient reader = new ElasticsearchPostSearchClient(http, endpoint, user, password, index);
        String post = UUID.randomUUID().toString();
        int cleanupStatus;
        try {
            PostSearchDocumentRequestDTO document = new PostSearchDocumentRequestDTO(post, "test-author", "管理联调搜索样本",
                    "life", 0, 0L, Instant.now().toString(), false);
            assertTrue(writer.bulk(List.of(new PostSearchBulkRequestDTO(1L, post, document))).get(0).success());
            assertEquals(200, http.send(HttpRequest.newBuilder(endpoint.resolve("/" + index + "/_refresh"))
                    .header("Authorization", authorization).POST(HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode());
            assertEquals(post, reader.search(new PostSearchQueryRequestDTO("联调", null, null, 0L, 20, null)).get(0).postId());
            PostSearchDocumentRequestDTO removed = new PostSearchDocumentRequestDTO(post, "test-author", "管理联调搜索样本",
                    "life", 0, 0L, document.createTime(), true);
            assertTrue(writer.bulk(List.of(new PostSearchBulkRequestDTO(2L, post, removed))).get(0).success());
            assertEquals(200, http.send(HttpRequest.newBuilder(endpoint.resolve("/" + index + "/_refresh"))
                    .header("Authorization", authorization).POST(HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode());
            assertTrue(reader.search(new PostSearchQueryRequestDTO("联调", null, null, 0L, 20, null)).isEmpty());
        } finally {
            cleanupStatus = http.send(HttpRequest.newBuilder(endpoint.resolve("/" + index))
                    .header("Authorization", authorization).DELETE().build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        }
        assertEquals(200, cleanupStatus);
        System.out.println("PASS：真实Elasticsearch独立索引建图、写入、检索、删除标记不可见及测试索引清理");
    }

    static void images(ConfigurableApplicationContext context) throws Exception {
        URI endpoint = URI.create(context.getEnvironment().getRequiredProperty("campus.minio.endpoint"));
        assertTrue(List.of("127.0.0.1", "localhost").contains(endpoint.getHost()), "仅允许本机服务");
        MinioObjectStorage storage = context.getBean(MinioObjectStorage.class);
        String bucket = "admin-check-" + UUID.randomUUID();
        String key = "images/2026/12/05/" + UUID.randomUUID();
        byte[] image = Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aN1sAAAAASUVORK5CYII=");
        java.lang.reflect.Method send = MinioObjectStorage.class.getDeclaredMethod("send", String.class, String.class, String.class, byte[].class);
        send.setAccessible(true);
        int objectCleanupStatus;
        int bucketCleanupStatus;
        try {
            storage.put(bucket, key, "image/png", image);
            assertArrayEquals(image, storage.get(bucket, key));
            HttpResponse<Void> anonymous = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                    endpoint.resolve("/" + bucket + "/" + key)).GET().build(), HttpResponse.BodyHandlers.discarding());
            assertEquals(403, anonymous.statusCode(), "对象不可匿名直读");
        } finally {
            // 正式存储接口没有删除能力；仅测试清理复用已有签名实现，不新增正式功能。
            HttpResponse<?> objectDeletion = (HttpResponse<?>) send.invoke(storage, "DELETE", "/" + bucket + "/" + key, null, new byte[0]);
            objectCleanupStatus = objectDeletion.statusCode();
            HttpResponse<?> bucketDeletion = (HttpResponse<?>) send.invoke(storage, "DELETE", "/" + bucket, null, new byte[0]);
            bucketCleanupStatus = bucketDeletion.statusCode();
        }
        assertEquals(204, objectCleanupStatus);
        assertEquals(204, bucketCleanupStatus);
        System.out.println("PASS：真实MinIO独立桶图片写入读回、匿名直读拒绝及测试对象和桶清理");
    }
}
