package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContentAuditApiTest {
    @Test
    void pendingCommentDoesNotAppearOrNotifyAndProfileRemainsUnchanged() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String author = api.login("student-a");
            String visitor = api.login("student-b");
            String post = api.approvedCall("POST", "/posts", author,
                    "{\"category\":\"life\",\"content\":\"已审核帖子\"}", 201).path("id").asText();
            JsonNode receipt = api.call("POST", "/posts/" + post + "/comments", visitor,
                    "{\"content\":\"待审核评论\"}", 201);
            assertEquals("WAITING", receipt.path("status").asText());
            assertEquals(0, api.call("GET", "/posts/" + post + "/comments", null, null, 200).path("items").size());
            assertEquals(0, api.call("GET", "/me/notifications/unread-count?type=comment", author, null, 200).path("count").asInt());
            api.elapseSeconds(11);
            JsonNode before = api.call("GET", "/me", author, null, 200);
            assertEquals("WAITING", api.call("PUT", "/me", author, "{\"nickname\":\"待审新名字\"}", 200).path("status").asText());
            assertEquals(before, api.call("GET", "/me", author, null, 200));
        }
    }
    @Test
    void newPostStaysPrivateAndCannotBeSubmittedTwiceImmediately() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String first = api.login("student-a");
            String second = api.login("student-b");
            String body = "{\"category\":\"life\",\"content\":\"只存在于待审核队列的内容\"}";
            JsonNode receipt = api.call("POST", "/posts", first, body, 201);
            assertEquals("WAITING", receipt.path("status").asText());
            assertFalse(receipt.path("resourceId").asText().isBlank());
            api.call("GET", "/posts/" + receipt.path("resourceId").asText(), second, null, 404);
            api.call("GET", "/posts/" + receipt.path("id").asText(), second, null, 404);
            assertEquals(0, api.call("GET", "/me/posts", first, null, 200).path("items").size());
            JsonNode mine = api.call("GET", "/me/post-records", first, null, 200);
            assertEquals(1, mine.path("items").size());
            assertEquals(receipt.path("resourceId"), mine.path("items").get(0).path("post").path("id"));
            assertEquals(0, api.call("GET", "/me/post-records", second, null, 200).path("items").size());
            api.call("GET", "/me/audits/pages", first, null, 404);
            api.call("POST", "/posts", first, body, 400);
            api.call("GET", "/me/post-records", null, null, 401);
            api.call("DELETE", "/posts/" + receipt.path("resourceId").asText(), second, null, 403);
            api.call("DELETE", "/posts/" + receipt.path("resourceId").asText(), first, null, 204);
            assertEquals(0, api.call("GET", "/me/post-records", first, null, 200).path("items").size());
        }
    }
}
