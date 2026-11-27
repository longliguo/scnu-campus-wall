package edu.scnu.campuswall.infrastructure.gateway;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.codec.digest.HmacUtils;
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
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

@Component
@Profile("local")
public class MinioObjectStorage implements MediaObjectStorage {
    private static final byte[] EMPTY = new byte[0];
    private static final String SIGNED_HEADERS = "host;x-amz-content-sha256;x-amz-date";
    private static final DateTimeFormatter AMZ_DATE =
            DateTimeFormatter.ofPattern("uuuuMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private final URI endpoint;
    private final String accessKey;
    private final byte[] signingSecret;
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(4)).build();

    public MinioObjectStorage(@Value("${campus.minio.endpoint}") URI endpoint,
                              @Value("${campus.minio.user}") String accessKey,
                              @Value("${campus.minio.password}") String secret) {
        this.endpoint = endpoint;
        this.accessKey = accessKey;
        this.signingSecret = ("AWS4" + secret).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void put(String bucket, String key, String contentType, byte[] bytes) {
        HttpResponse<byte[]> response = send("PUT", objectPath(bucket, key), contentType, bytes);
        if (response.statusCode() == 404) {
            createBucket(bucket);
            response = send("PUT", objectPath(bucket, key), contentType, bytes);
        }
        requireSuccess(response);
    }

    @Override
    public byte[] get(String bucket, String key) {
        HttpResponse<byte[]> response = send("GET", objectPath(bucket, key), null, EMPTY);
        requireSuccess(response);
        return response.body();
    }

    private void createBucket(String bucket) {
        HttpResponse<byte[]> response = send("PUT", "/" + bucket, null, EMPTY);
        if (response.statusCode() == 409 && new String(response.body(), StandardCharsets.UTF_8)
                .contains("<Code>BucketAlreadyOwnedByYou</Code>")) return;
        requireSuccess(response);
    }

    private HttpResponse<byte[]> send(String method, String path, String type, byte[] bytes) {
        URI uri = endpoint.resolve(path);
        String now = AMZ_DATE.format(Instant.now());
        String day = now.substring(0, 8);
        String hash = DigestUtils.sha256Hex(bytes);
        String canonical = String.join("\n", method, uri.getRawPath(), "",
                "host:" + uri.getRawAuthority(), "x-amz-content-sha256:" + hash, "x-amz-date:" + now, "",
                SIGNED_HEADERS, hash);
        String scope = day + "/us-east-1/s3/aws4_request";
        String sign = String.join("\n", "AWS4-HMAC-SHA256", now, scope, DigestUtils.sha256Hex(canonical));
        byte[] dateKey = hmac(signingSecret, day);
        byte[] regionKey = hmac(dateKey, "us-east-1");
        byte[] serviceKey = hmac(regionKey, "s3");
        String signature = HexFormat.of().formatHex(hmac(hmac(serviceKey, "aws4_request"), sign));

        HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(15))
                .header("x-amz-date", now).header("x-amz-content-sha256", hash)
                .header("Authorization", "AWS4-HMAC-SHA256 Credential=" + accessKey + "/" + scope
                        + ", SignedHeaders=" + SIGNED_HEADERS + ", Signature=" + signature)
                .method(method, bytes.length == 0 ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(bytes));
        if (type != null) request.header("Content-Type", type);
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("MinIO 请求中断", e);
        } catch (IOException e) {
            throw new IllegalStateException("MinIO 请求失败", e);
        }
    }

    private static byte[] hmac(byte[] key, String input) {
        return new HmacUtils("HmacSHA256", key).hmac(input);
    }

    private static String objectPath(String bucket, String key) {
        if (!bucket.matches("[a-z0-9][a-z0-9-]{1,61}[a-z0-9]") || !key.matches("images/[0-9a-f-]{36}")) {
            throw new IllegalArgumentException("无效的 MinIO 存储路径");
        }
        return "/" + bucket + "/" + key;
    }

    private static void requireSuccess(HttpResponse<?> response) {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("MinIO 返回 HTTP " + response.statusCode());
        }
    }
}
