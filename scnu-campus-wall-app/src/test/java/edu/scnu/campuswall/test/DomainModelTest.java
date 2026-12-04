package edu.scnu.campuswall.test;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CategoryVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DomainModelTest {
    @Test
    void publicationFactoryChecksPostRulesAndCopiesImages() {
        ArrayList<String> images = new ArrayList<String>(List.of("media"));
        PostAggregate post = PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "  正文  ", images, " qq ", " 12345 ");
        images.clear();
        assertEquals("正文", post.content());
        assertEquals("qq", post.contactType());
        assertEquals("12345", post.contactAccount());
        assertEquals(List.of("media"), post.images());
        assertEquals(4, java.util.UUID.fromString(post.id()).version());
        assertThrows(BusinessException.class, () -> PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), " ", null, null, null));
        assertThrows(BusinessException.class, () -> PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "字".repeat(2001), null, null, null));
        assertThrows(BusinessException.class, () -> PostAggregate.publish("user", new CategoryVO("feature", "校花校草", false), "正文", null, null, null));
        assertThrows(BusinessException.class, () -> PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", java.util.Collections.nCopies(10, "media"), null, null));
        assertThrows(BusinessException.class, () -> PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", null, "qq", "123"));
        assertThrows(BusinessException.class, () -> PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", null, "", "12345"));
        assertThrows(BusinessException.class, () -> PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", null, "other", "12345"));
        assertEquals(2000, PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "字".repeat(2000), null, null, null).content().length());
    }

    @Test
    void commentFactorySupportsImageOnlyCommentsButRejectsEmptyOrOversizedInput() {
        CommentEntity imageOnly = CommentEntity.create("post", "user", "root", "reply", null, List.of("media"));
        assertEquals("", imageOnly.content());
        assertEquals("root", imageOnly.parentId());
        assertEquals("reply", imageOnly.replyToId());
        assertEquals(4, java.util.UUID.fromString(imageOnly.id()).version());
        assertEquals("正文", CommentEntity.create("post", "user", null, null, " 正文 ", null).content());
        assertThrows(BusinessException.class, () -> CommentEntity.create("post", "user", null, null, " ", null));
        assertThrows(BusinessException.class, () -> CommentEntity.create("post", "user", null, null, "字".repeat(501), null));
        assertThrows(BusinessException.class, () -> CommentEntity.create("post", "user", null, null, "正文", List.of("a", "b")));
        assertEquals(500, CommentEntity.create("post", "user", null, null, "字".repeat(500), null).content().length());
    }

    @Test
    void profileChecksNicknameAndNormalizesItWithinTheEntity() {
        ProfileEntity profile = new ProfileEntity("user", "原昵称", "", "unverified", "");
        assertThrows(BusinessException.class, () -> profile.withDetails("  ", ""));
        assertThrows(BusinessException.class, () -> profile.withDetails("字".repeat(25), ""));
        ProfileEntity updated = profile.withDetails("  新昵称  ", "media");
        assertEquals("新昵称", updated.nickname());
        assertEquals("原昵称", profile.nickname());
        assertEquals("media", updated.avatar());
    }

    @Test
    void profileRejectsUnsupportedVerificationRoles() {
        ProfileEntity profile = new ProfileEntity("user", "昵称", "", "unverified", "");
        assertThrows(BusinessException.class, () -> profile.verifyAs("admin"));
        assertThrows(BusinessException.class, () -> profile.verifyAs(null));
        for (String role : List.of("student", "freshman", "alumni")) {
            ProfileEntity verified = profile.verifyAs(role);
            assertEquals(role, verified.role());
            assertEquals("verified", verified.verification());
        }
        assertEquals("unverified", profile.verification());
    }

    @Test
    void removedPostCannotGainViewsAndRemovalRemainsOwnerOnlyAndIdempotent() {
        PostAggregate post = restoredPost();
        assertEquals(1, post.viewed().views());
        assertThrows(BusinessException.class, () -> post.remove("other"));
        PostAggregate removed = post.remove("user");
        assertSame(removed, removed.remove("user"));
        assertThrows(BusinessException.class, removed::viewed);
        assertThrows(BusinessException.class, () -> removed.remove("other"));
    }

    @Test
    void pageOwnsAnImmutableSnapshotOfItsItems() {
        ArrayList<String> items = new ArrayList<String>(List.of("first"));
        PageVO<String> page = new PageVO<String>(items, true, new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, java.time.Instant.EPOCH, "cursor"));
        items.clear();
        assertEquals(List.of("first"), page.items());
        assertThrows(UnsupportedOperationException.class, () -> page.items().add("second"));
        assertEquals(new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, java.time.Instant.EPOCH, "cursor"), page.nextCursor());
    }

    @Test
    void commentThreadOwnsAnImmutableSnapshotOfItsReplies() {
        CommentEntity root = new CommentEntity("root", "post", "user", null, null,
                "正文", List.of(), Instant.EPOCH);
        ArrayList<CommentEntity> replies = new ArrayList<CommentEntity>(List.of(root));
        CommentThreadVO thread = new CommentThreadVO(root, replies);
        replies.clear();
        assertEquals(List.of(root), thread.replies());
        assertThrows(UnsupportedOperationException.class, () -> thread.replies().clear());
    }

    @Test
    void restoringHistoricalPostDoesNotApplyNewPublicationEligibility() {
        PostAggregate history = restoredPost();
        assertEquals(new CategoryVO("feature", "校花校草", false), history.category());
        assertEquals("", history.content());
    }

    private static PostAggregate restoredPost() {
        return new PostAggregate("post", "user", new CategoryVO("feature", "校花校草", false), "", List.of(),
                "", "", false, 0, Instant.EPOCH, 0, false);
    }

    @Test
    void rejectsMissingMediaIdentifiersAsBusinessErrors() {
        List<String> invalid = java.util.Arrays.asList((String) null);
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> PostAggregate.publish("user", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", invalid, "", ""));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> CommentEntity.create("post", "user", null, null, "正文", invalid));
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> new edu.scnu.campuswall.domain.post.model.entity.ReportCommandEntity(
                        "post", "user", null, "描述", invalid));
    }
}
