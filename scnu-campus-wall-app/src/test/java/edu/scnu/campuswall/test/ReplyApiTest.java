package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ReplyApiTest {
    @Test
    void pagesRepliesAndResolvesNotificationTargetsWithoutLosingThreadContext() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String author = api.login("student-a");
            String visitor = api.login("student-b");
            String post = api.approvedCall("POST", "/posts", author,
                    "{\"category\":\"life\",\"content\":\"回复分页测试\",\"images\":[]}", 201).path("id").asText();
            String path = "/posts/" + post + "/comments";
            String root = api.approvedCall("POST", path, visitor, "{\"content\":\"根评论\"}", 201).path("id").asText();
            List<String> ids = new ArrayList<String>();
            for (int index = 0; index < 7; index++) {
                ids.add(api.approvedCall("POST", path, author, "{\"content\":\"回复" + index
                        + "\",\"replyToCommentId\":\"" + root + "\"}", 201).path("id").asText());
            }
            JsonNode thread = api.approvedCall("GET", path, null, null, 200).path("items").get(0);
            assertEquals(3, thread.path("replies").size());
            assertTrue(thread.path("repliesHasMore").asBoolean());
            String cursor = thread.path("repliesNextCursor").asText();
            JsonNode next = api.approvedCall("GET", path + "/" + root + "/replies?size=2&cursor=" + cursor, null, null, 200);
            assertEquals(ids.get(3), next.path("items").get(0).path("id").asText());
            assertTrue(next.path("hasMore").asBoolean());
            JsonNode last = api.approvedCall("GET", path + "/" + root + "/replies?size=2&cursor="
                    + next.path("nextCursor").asText(), null, null, 200);
            assertEquals(ids.get(6), last.path("items").get(1).path("id").asText());
            assertFalse(last.path("hasMore").asBoolean());
            JsonNode context = api.approvedCall("GET", path + "/" + ids.get(6) + "/thread", null, null, 200);
            assertEquals(root, context.path("id").asText());
            assertEquals(3, context.path("replies").size());
            api.approvedCall("GET", path + "/" + ids.get(0) + "/replies", null, null, 400);
            api.approvedCall("GET", path + "/" + root + "/replies?size=101", null, null, 400);
            api.approvedCall("GET", path + "/" + root + "/replies?cursor=invalid", null, null, 400);
            api.approvedCall("GET", "/posts/other/comments/" + root + "/replies", null, null, 404);
            assertFalse(api.approvedCall("GET", "/me/notifications?type=comment", visitor, null, 200).path("items").isEmpty());
        }
    }
}
