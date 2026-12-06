package edu.scnu.campuswall.test;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContentAuditApiTest {
    @Test
    void automaticallyApprovedCommentReplyAndProfileBecomeVisibleOnlyOnce() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String author = api.login("student-a");
            String visitor = api.login("student-b");
            String post = api.approvedCall("POST", "/posts", author,
                    "{\"category\":\"life\",\"content\":\"自动发布验证\"}", 201).path("id").asText();
            String comments = "/posts/" + post + "/comments";
            JsonNode rootDraft = api.call("POST", comments, visitor, "{\"content\":\"自动获批评论\"}", 201);
            approveFromHistory(api, rootDraft.path("id").asText(), "ALIYUN");
            String root = api.audit(rootDraft.path("id").asText()).resourceId();
            assertNotNull(root);
            assertEquals(root, api.call("GET", comments, null, null, 200).path("items").get(0).path("id").asText());
            api.elapseSeconds(61);
            JsonNode replyDraft = api.call("POST", comments, author,
                    "{\"content\":\"自动获批回复\",\"replyToCommentId\":\"" + root + "\"}", 201);
            approveFromHistory(api, replyDraft.path("id").asText(), "BAILIAN");
            api.processAudits();
            assertEquals(2, api.call("GET", "/posts/" + post, null, null, 200).path("comments").asInt());
            assertEquals(1, api.call("GET", comments + "/" + root + "/replies", null, null, 200).path("items").size());
            assertEquals(1, api.call("GET", "/me/notifications?type=comment", author, null, 200).path("items").size());
            api.elapseSeconds(61);
            JsonNode profile = api.call("PUT", "/me", visitor, "{\"nickname\":\"自动获批昵称\"}", 200);
            approveFromHistory(api, profile.path("id").asText(), "ALIYUN");
            assertEquals("自动获批昵称", api.call("GET", "/me", visitor, null, 200).path("nickname").asText());
            assertNotNull(api.audit(profile.path("id").asText()).resourceId());
        }
    }

    private static void approveFromHistory(ApiClient api, String id, String source) {
        edu.scnu.campuswall.domain.audit.model.entity.AuditEntity draft = api.audit(id);
        api.seedAudit(new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity("history-" + id, draft.scene(),
                draft.authorId(), draft.text(), draft.imagesJson(), draft.payload(), "APPROVED", "", "history-resource",
                draft.ruleVersion(), draft.contentHash(), draft.createTime(), draft.updateTime(), source));
        api.processAudits();
        assertEquals("APPROVED", api.audit(id).status());
        assertEquals("HISTORY", api.audit(id).source());
    }

    @Test
    void imageReplyApprovalPreservesTargetImageCountsAndNotificationWhileRejectionCreatesNothing() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String author = api.login("student-a");
            String visitor = api.login("student-b");
            String post = api.approvedCall("POST", "/posts", author,
                    "{\"category\":\"life\",\"content\":\"图文回复审核链路\"}", 201).path("id").asText();
            String comments = "/posts/" + post + "/comments";
            String root = api.approvedCall("POST", comments, author, "{\"content\":\"根评论\"}", 201).path("id").asText();
            String image = upload(api, visitor);
            JsonNode reply = api.approvedCall("POST", comments, visitor,
                    "{\"content\":\"图文回复\",\"replyToCommentId\":\"" + root + "\",\"images\":[\"" + image + "\"]}", 201);
            assertEquals(root, reply.path("rootCommentId").asText());
            assertEquals(api.call("GET", "/me", visitor, null, 200).path("nickname"), reply.path("author"));
            assertEquals(image, reply.path("images").get(0).asText());
            assertEquals(2, api.call("GET", "/posts/" + post, null, null, 200).path("comments").asInt());
            JsonNode notifications = api.call("GET", "/me/notifications?type=comment", author, null, 200).path("items");
            assertEquals(1, notifications.size());
            assertEquals(reply.path("id"), notifications.get(0).path("commentId"));
            api.elapseSeconds(61);
            JsonNode rejected = api.call("POST", comments, visitor,
                    "{\"content\":\"拒绝图文回复\",\"replyToCommentId\":\"" + root + "\",\"images\":[\"" + image + "\"]}", 201);
            api.rejectAudit(rejected.path("id").asText(), "拒绝原因");
            assertEquals(2, api.call("GET", "/posts/" + post, null, null, 200).path("comments").asInt());
            assertEquals(1, api.call("GET", "/me/notifications?type=comment", author, null, 200).path("items").size());
            assertEquals(1, api.call("GET", comments + "/" + root + "/replies", null, null, 200).path("items").size());
        }
    }

    @Test
    void profileApprovalChangesNicknameAndAvatarButRejectedChangesPreserveBoth() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String user = api.login("student-a");
            String image = upload(api, user);
            JsonNode approved = api.approvedCall("PUT", "/me", user,
                    "{\"nickname\":\"头像批准验证\",\"avatar\":\"" + image + "\"}", 200);
            assertEquals("头像批准验证", approved.path("nickname").asText());
            assertEquals(image, approved.path("avatar").asText());
            api.elapseSeconds(61);
            JsonNode pending = api.call("PUT", "/me", user, "{\"nickname\":\"拒绝后的昵称\",\"avatar\":\"\"}", 200);
            assertEquals(approved, api.call("GET", "/me", user, null, 200));
            api.rejectAudit(pending.path("id").asText(), "资料拒绝验证");
            assertEquals(approved, api.call("GET", "/me", user, null, 200));
        }
    }

    @Test
    void removedAuthorsAndWithdrawnPostsCannotBeRepublishedByWorkersOrOldApproval() throws Exception {
        try (ApiClient api = new ApiClient(true)) {
            String author = api.login("student-a");
            String visitor = api.login("student-b");
            String post = api.approvedCall("POST", "/posts", author,
                    "{\"category\":\"life\",\"content\":\"注销审批验证\"}", 201).path("id").asText();
            JsonNode comment = api.call("POST", "/posts/" + post + "/comments", visitor,
                    "{\"content\":\"作者将注销的待审评论\"}", 201);
            api.call("DELETE", "/me", visitor, null, 204);
            assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                    () -> api.approveAudit(comment.path("id").asText()));
            assertEquals(0, api.call("GET", "/posts/" + post + "/comments", null, null, 200).path("items").size());
            assertEquals(0, api.call("GET", "/me/notifications?type=comment", author, null, 200).path("items").size());
            api.elapseSeconds(61);
            JsonNode withdrawn = api.call("POST", "/posts", author,
                    "{\"category\":\"life\",\"content\":\"用户撤回的待审帖子\"}", 201);
            api.call("DELETE", "/posts/" + withdrawn.path("resourceId").asText(), author, null, 204);
            api.approveAudit(withdrawn.path("id").asText());
            api.call("GET", "/posts/" + withdrawn.path("resourceId").asText(), null, null, 404);
            java.time.Instant now = java.time.Instant.now();
            api.seedAudit(new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity("withdrawn-legacy", "POST", "student-a",
                    "撤回旧稿", "[]", "[\"life\",\"\",\"\",\"\",\"\"]", "PROCESSING", "", null, 3, "withdrawn-legacy", now, now));
            api.call("DELETE", "/posts/withdrawn-legacy", author, null, 204);
            assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class, () -> api.approveAudit("withdrawn-legacy"));
            api.call("GET", "/posts/withdrawn-legacy", null, null, 404);
            api.elapseSeconds(61);
            JsonNode profile = api.call("PUT", "/me", author, "{\"nickname\":\"注销后的资料\"}", 200);
            api.seedAudit(new edu.scnu.campuswall.domain.audit.model.entity.AuditEntity("deleted-author-legacy", "POST", "student-a",
                    "注销作者旧稿", "[]", "[\"life\",\"\",\"\",\"\",\"\"]", "PENDING", "", null, 3, "deleted-author-legacy", now, now));
            api.call("DELETE", "/me", author, null, 204);
            assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                    () -> api.approveAudit(profile.path("id").asText()));
            assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class, () -> api.approveAudit("deleted-author-legacy"));
            api.call("GET", "/posts/deleted-author-legacy", null, null, 404);
        }
    }

    private static String upload(ApiClient api, String token) throws Exception {
        byte[] png = java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/X7sAAAAASUVORK5CYII=");
        java.io.ByteArrayOutputStream multipart = new java.io.ByteArrayOutputStream();
        multipart.writeBytes(("--campus\r\nContent-Disposition: form-data; name=\"file\"; filename=\"test.png\"\r\nContent-Type: image/png\r\n\r\n")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        multipart.writeBytes(png);
        multipart.writeBytes("\r\n--campus--\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return api.call("POST", "/media", token, "multipart/form-data; boundary=campus", multipart.toByteArray(), 200).path("url").asText();
    }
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
