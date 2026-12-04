package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class OwnPostApiTest {
    @Test void mixesOwnPublishedAndPendingWithoutDuplicates() throws Exception {
        try(ApiClient api = new ApiClient(true)) {
            String user = api.login("student-a");
            String other = api.login("student-b");
            api.approvedCall("POST", "/posts", user, "{\"category\":\"life\", \"content\":\"已通过\"}", 201);
            api.elapseSeconds(11);
            JsonNode rejected = api.call("POST", "/posts", user, "{\"category\":\"life\", \"content\":\"未通过\"}", 201);
            api.rejectAudit(rejected.path("id").asText(), "请遵守社区规范");
            api.elapseSeconds(11);
            api.call("POST", "/posts", user, "{\"category\":\"life\", \"content\":\"审核中\"}", 201);
            JsonNode first = api.call("GET", "/me/post-records?size=1", user, null, 200);
            assertEquals("WAITING", first.path("items").get(0).path("status").asText());
            assertTrue(first.path("hasMore").asBoolean());
            JsonNode next = api.call("GET", "/me/post-records?page=2&size=1", user, null, 200);
            assertEquals("REJECTED", next.path("items").get(0).path("status").asText());
            assertEquals("请遵守社区规范", next.path("items").get(0).path("reason").asText());
            assertTrue(next.path("hasMore").asBoolean());
            next = api.call("GET", "/me/post-records?page=3&size=1", user, null, 200);
            assertEquals("APPROVED", next.path("items").get(0).path("status").asText());
            assertFalse(next.path("hasMore").asBoolean());
            assertEquals(0, api.call("GET", "/me/post-records", other, null, 200).path("items").size());
            api.call("GET", "/me/post-records", null, null, 401);
            api.call("GET", "/me/post-records?page=0", user, null, 400);
        }
    }
}
