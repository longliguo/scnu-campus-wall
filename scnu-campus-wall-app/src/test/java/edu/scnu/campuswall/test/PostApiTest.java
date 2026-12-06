package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class PostApiTest {
    @Test
    void boundsSearchLengthIncludingEmojiAndAllowsEmptyKeyword() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            for (String keyword : new String[]{"a".repeat(60), "😀".repeat(30), "", "  校园  "}) {
                api.approvedCall("GET", "/posts?q=" + java.net.URLEncoder.encode(keyword, StandardCharsets.UTF_8), null, null, 200);
            }
            for (String keyword : new String[]{"a".repeat(61), "😀".repeat(30) + "a", "😀"}) {
                api.approvedCall("GET", "/posts?q=" + java.net.URLEncoder.encode(keyword, StandardCharsets.UTF_8), null, null, 400);
            }
        }
    }

    @Test
    void uploadsAndListsPostsByCategoryAndKeyword() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String first = api.login("student-a");
            String second = api.login("student-b");
            assertEquals(7, api.approvedCall("GET", "/categories", null, null, 200).size());
            api.approvedCall("GET", "/posts?size=101", null, null, 400);
            api.approvedCall("POST", "/posts", first, "{\"category\":\"life\",\"content\":\"  \"}", 400);
            api.approvedCall("POST", "/posts", first, "{\"category\":\"unknown\",\"content\":\"正文\"}", 400);
            api.approvedCall("POST", "/posts", first,
                    "{\"category\":\"life\",\"content\":\"正文\",\"images\":[null]}", 400);
            byte[] broken = multipart("image/png", "wrong".getBytes(StandardCharsets.UTF_8));
            api.call("POST", "/media", first, "multipart/form-data; boundary=campus", broken, 400);
            byte[] png = Base64.getDecoder().decode(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/X7sAAAAASUVORK5CYII=");
            String image = api.call("POST", "/media", first, "multipart/form-data; boundary=campus",
                    multipart("image/png", png), 200).path("url").asText();
            String payload = "{\"category\":\"life\",\"content\":\"联调蓝花楹\",\"images\":[\"" + image + "\"]}";
            api.approvedCall("POST", "/posts", second, payload, 403);
            String id = api.approvedCall("POST", "/posts", first, payload, 201).path("id").asText();
            assertEquals(image, api.approvedCall("GET", "/posts/" + id + "/report-target", first, null, 200)
                    .path("images").get(0).asText());
            api.approvedCall("PATCH", "/me", second, "{\"avatar\":\"" + image + "\"}", 403);
            assertEquals(image, api.approvedCall("PATCH", "/me", first, "{\"avatar\":\"" + image + "\"}", 200)
                    .path("avatar").asText());
            assertEquals(4, java.util.UUID.fromString(id).version());
            api.approvedCall("GET", "/posts/1", null, null, 404);
            api.approvedCall("GET", "/posts?q=t", null, null, 400);
            api.approvedCall("GET", "/posts?q=%E6%88%91", null, null, 400);
            JsonNode page = api.approvedCall("GET", "/posts?category=life&q=%E8%93%9D%E8%8A%B1%E6%A5%B9", null, null, 200);
            assertEquals(id, page.path("items").get(0).path("id").asText());
            assertFalse(page.path("hasMore").asBoolean());
            assertEquals(1, api.approvedCall("GET", "/me/posts", first, null, 200).path("items").size());
            assertEquals(0, api.approvedCall("GET", "/me/posts", second, null, 200).path("items").size());
            assertEquals(1, api.approvedCall("GET", "/posts/" + id, null, null, 200).path("views").asInt());
            assertTrue(api.approvedCall("GET", "/posts/hot", null, null, 200).path("items").size() > 0);
            assertTrue(api.approvedCall("GET", "/posts", null, null, 200).path("items").get(0).path("pinned").asBoolean());
        }
    }

    private static byte[] multipart(String type, byte[] content) {
        ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        out.writeBytes(("--campus\r\nContent-Disposition: form-data; name=\"file\"; filename=\"test.png\"\r\n"
                + "Content-Type: " + type + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.writeBytes(content);
        out.writeBytes("\r\n--campus--\r\n".getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }
}
