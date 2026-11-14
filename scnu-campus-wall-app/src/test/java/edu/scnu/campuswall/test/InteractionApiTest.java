package edu.scnu.campuswall.test;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class InteractionApiTest {
    @Test
    void exposesAuthorVerificationOnPostsAndComments() throws Exception {
        try (var api = new ApiClient(true)) {
            String author = api.login("student-a");
            String visitor = api.login("student-b");
            String id = publish(api, author, "认证标识测试");
            assertFalse(api.call("GET", "/posts/" + id, null, null, 200).path("authorVerified").asBoolean());
            api.call("POST", "/me/verification", author, "{\"role\":\"student\",\"sample\":\"demo\",\"accepted\":true}", 200);
            assertTrue(api.call("GET", "/posts/" + id, null, null, 200).path("authorVerified").asBoolean());
            api.call("POST", "/posts/" + id + "/comments", author, "{\"content\":\"楼主评论\"}", 201);
            var comment = api.call("GET", "/posts/" + id + "/comments", visitor, null, 200).path("items").get(0);
            assertTrue(comment.path("postAuthor").asBoolean());
            assertTrue(comment.path("authorVerified").asBoolean());
            api.call("PUT", "/posts/" + id + "/like", visitor, "{\"active\":true}", 200);
            assertFalse(api.call("GET", "/me/notifications?type=like", author, null, 200)
                    .path("items").get(0).path("actorVerified").asBoolean(true));
            api.call("PUT", "/posts/" + id + "/like", visitor, "{\"active\":false}", 200);
            api.call("POST", "/me/verification", visitor, "{\"role\":\"student\",\"sample\":\"demo\",\"accepted\":true}", 200);
            api.call("PUT", "/posts/" + id + "/like", visitor, "{\"active\":true}", 200);
            assertTrue(api.call("GET", "/me/notifications?type=like", author, null, 200)
                    .path("items").get(0).path("actorVerified").asBoolean());
            api.call("POST", "/posts/" + id + "/comments", visitor, "{\"content\":\"已认证评论\"}", 201);
            assertTrue(api.call("GET", "/me/notifications?type=comment", author, null, 200)
                    .path("items").get(0).path("actorVerified").asBoolean());
        }
    }
    @Test
    void supportsCommentImagesAndOwnerPostRemoval() throws Exception {
        try (var api = new ApiClient(true)) {
            String author = api.login("student-a");
            String visitor = api.login("student-b");
            String path = "/posts/" + publish(api, author, "图文评论联调");
            byte[] png = Base64.getDecoder().decode(
                    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/X7sAAAAASUVORK5CYII=");
            var multipart = new java.io.ByteArrayOutputStream();
            multipart.writeBytes(("--campus\r\nContent-Disposition: form-data; name=\"file\"; filename=\"test.png\"\r\n"
                    + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            multipart.writeBytes(png);
            multipart.writeBytes("\r\n--campus--\r\n".getBytes(StandardCharsets.UTF_8));
            String image = api.call("POST", "/media", visitor, "multipart/form-data; boundary=campus",
                    multipart.toByteArray(), 200).path("url").asText();
            String draft = "{\"content\":\"图片评论\",\"images\":[\"" + image + "\"]}";
            api.call("POST", path + "/comments", author, draft, 403);
            api.call("POST", path + "/comments", visitor, draft, 201);
            assertEquals(image, api.call("GET", path + "/comments", null, null, 200)
                    .path("items").get(0).path("images").get(0).asText());
            var target = api.call("GET", path + "/report-target", visitor, null, 200);
            assertEquals(0, target.path("views").asInt());
            String report = "{\"postId\":\"" + target.path("id").asText() + "\""
                    + ",\"type\":\"垃圾信息\",\"reason\":\"联调证据\",\"images\":[\"" + image + "\"]}";
            api.call("POST", "/reports", author, report, 403);
            assertTrue(api.call("POST", "/reports", visitor, report, 200).path("created").asBoolean());

            api.call("PUT", path + "/favorite", visitor, "{\"active\":true}", 200);
            api.call("DELETE", path, visitor, null, 403);
            api.call("DELETE", path, author, null, 204);
            api.call("DELETE", path, author, null, 204);
            api.call("GET", path, null, null, 404);
            assertTrue(api.call("GET", "/me/favorites", visitor, null, 200).path("items").isEmpty());
            assertFalse(api.call("GET", "/me/notifications?type=comment", author, null, 200)
                    .path("items").get(0).path("postAvailable").asBoolean(true));
        }
    }

    @Test
    void runsTwoAccountCommunityFlow() throws Exception {
        try (var api = new ApiClient(true)) {
            String first = api.login("student-a");
            String second = api.login("student-b");
            String post = publish(api, first, "校园联调帖");
            String other = publish(api, first, "第二篇联调帖");
            String path = "/posts/" + post;
            for (int attempt = 0; attempt < 2; attempt++) {
                api.call("PUT", path + "/like", second, "{\"active\":true}", 200);
                api.call("PUT", path + "/favorite", second, "{\"active\":true}", 200);
            }
            assertEquals(1, api.call("GET", "/me/favorites", second, null, 200).path("items").size());
            var liked = api.call("GET", path, second, null, 200);
            assertTrue(liked.path("liked").asBoolean());
            assertTrue(liked.path("favorited").asBoolean());
            assertEquals(1, liked.path("likes").asInt());
            assertEquals(1, api.call("GET", "/me/notifications?type=like", first, null, 200).path("items").size());
            assertEquals(0, api.call("GET", "/me/notifications?type=like", second, null, 200).path("items").size());
            String root = api.call("POST", path + "/comments", second, "{\"content\":\"你好\"}", 201).path("id").asText();
            String commentLike = path + "/comments/" + root + "/like";
            for (int attempt = 0; attempt < 2; attempt++) {
                var reaction = api.call("PUT", commentLike, first, "{\"active\":true}", 200);
                assertEquals(1, reaction.path("likes").asInt());
                assertTrue(reaction.path("liked").asBoolean());
            }
            var commentLikes = api.call("GET", "/me/notifications?type=like", second, null, 200).path("items");
            assertEquals(1, commentLikes.size());
            assertEquals(root, commentLikes.get(0).path("commentId").asText());
            api.call("PUT", commentLike, first, "{\"active\":false}", 200);
            assertTrue(api.call("GET", "/me/notifications?type=like", second, null, 200).path("items").isEmpty());
            String reply = "{\"content\":\"收到\",\"parentId\":\"" + root + "\"}";
            api.call("POST", "/posts/" + other + "/comments", first, reply, 400);
            api.call("POST", path + "/comments", first, reply, 201);
            api.call("POST", path + "/comments", first, "{\"content\":\"作者补充\"}", 201);
            var comments = api.call("GET", path + "/comments?sort=heat", null, null, 200).path("items");
            assertEquals(root, comments.get(0).path("id").asText());
            assertEquals(root, comments.get(0).path("replies").get(0).path("parentId").asText());
            assertEquals(1, api.call("GET", "/me/notifications?type=comment", first, null, 200).path("items").size());
            assertEquals(post, api.call("GET", "/me/notifications?type=comment", second, null, 200)
                    .path("items").get(0).path("postId").asText());
            assertEquals(1, api.call("GET", "/me/notifications?type=comment&unreadOnly=true", first,
                    null, 200).path("items").size());
            api.call("PUT", "/me/notifications/read", first, "{\"type\":\"comment\",\"throughId\":\""
                    + api.call("GET", "/me/notifications?type=comment", first, null, 200)
                            .path("items").get(0).path("id").asText() + "\"}", 204);
            assertTrue(api.call("GET", "/me/notifications?type=comment&unreadOnly=true", first,
                    null, 200).path("items").isEmpty());
            assertEquals(1, api.call("GET", "/me/notifications?type=comment", first, null, 200).path("items").size());
            api.call("PUT", path + "/like", second, "{\"active\":false}", 200);
            assertEquals(0, api.call("GET", path, second, null, 200).path("likes").asInt());
            String report = "{\"postId\":\"" + post + "\",\"reason\":\"测试举报\"}";
            assertTrue(api.call("POST", "/reports", second, report, 200).path("created").asBoolean());
            assertFalse(api.call("POST", "/reports", second, report, 200).path("created").asBoolean());
            api.call("POST", "/feedback", second, "{\"content\":\"联调反馈\"}", 200);
        }
    }

    private String publish(ApiClient api, String token, String content) throws Exception {
        return api.call("POST", "/posts", token, "{\"category\":\"life\",\"content\":\"" + content + "\"}", 201)
                .path("id").asText();
    }
}
