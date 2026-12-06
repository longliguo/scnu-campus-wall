package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class OwnPostApiTest {
    @Test void ownerCanRemoveLegacyDraftWithoutPublishedPost() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String user = api.login("student-a");
            String other = api.login("student-b");
            for (String state : java.util.List.of("WAITING", "PROCESSING", "PENDING", "REJECTED", "ERROR")) {
                String id = "legacy-" + state;
                api.seedAudit(new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity(
                        id, "POST", "student-a", "旧稿", "[]", "[\"life\",\"\",\"\",\"\",\"\"]",
                        state, "", null, 3, "legacy-hash", java.time.Instant.now(), java.time.Instant.now()));
                JsonNode rows = api.call("GET", "/me/post-records", user, null, 200);
                assertEquals(id, rows.path("items").get(0).path("post").path("id").asText());
                api.call("DELETE", "/posts/" + id, null, null, 401);
                api.call("DELETE", "/posts/" + id, other, null, 404);
                api.call("DELETE", "/posts/" + id, user, null, 204);
                assertEquals(0, api.call("GET", "/me/post-records", user, null, 200).path("items").size());
            }
            api.processAudits();
            assertEquals(0, api.call("GET", "/me/post-records", user, null, 200).path("items").size());
        }
    }

    @Test void ownerCanRemovePostsInAllSixAuditStates() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String user = api.login("student-a");
            String other = api.login("student-b");
            for (String state : java.util.List.of("WAITING", "PROCESSING", "PENDING", "REJECTED", "APPROVED", "ERROR")) {
                api.elapseSeconds(61);
                JsonNode receipt = "APPROVED".equals(state)
                        ? api.approvedCall("POST", "/posts", user, "{\"category\":\"life\",\"content\":\"删除测试APPROVED\"}", 201)
                        : api.call("POST", "/posts", user, "{\"category\":\"life\",\"content\":\"删除测试" + state + "\"}", 201);
                if ("PENDING".equals(state)) api.processAudits();
                if ("REJECTED".equals(state)) api.rejectAudit(receipt.path("id").asText(), "拒绝测试");
                if (java.util.Set.of("PROCESSING", "ERROR").contains(state)) {
                    api.seedAudit(new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity(
                            receipt.path("id").asText(), "POST", "student-a", "删除测试" + state, "[]",
                            "[\"life\",\"\",\"\",\"\",\"\"]", state, "", receipt.path("resourceId").asText(),
                            3, "hash-" + state, java.time.Instant.now(), java.time.Instant.now()));
                }
                JsonNode record = api.call("GET", "/me/post-records", user, null, 200).path("items").get(0);
                assertEquals(state, record.path("status").asText());
                String id = record.path("post").path("id").asText();
                api.call("DELETE", "/posts/" + id, other, null, 403);
                api.call("DELETE", "/posts/" + id, user, null, 204);
                assertEquals(0, api.call("GET", "/me/post-records", user, null, 200).path("items").size());
            }
        }
    }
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
