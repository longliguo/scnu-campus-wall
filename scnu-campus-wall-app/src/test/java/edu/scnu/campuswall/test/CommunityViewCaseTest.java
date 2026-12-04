package edu.scnu.campuswall.test;
import edu.scnu.campuswall.cases.community.impl.CommunityViewCaseImpl;
import edu.scnu.campuswall.cases.community.model.CommentView;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import edu.scnu.campuswall.types.paging.PageVO;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class CommunityViewCaseTest {
    @Test void notificationBatchKeepsDeletedPostsAndCursor() {
        IPostService posts = mock(IPostService.class);
        IInteractionService interactions = mock(IInteractionService.class);
        IProfileService profiles = mock(IProfileService.class);
        INotificationService notices = mock(INotificationService.class);
        CommunityViewCaseImpl views = new CommunityViewCaseImpl(posts, interactions, profiles, notices);
        edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity event =
                new edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity("n", "user", "a", "like", "deleted", null, "", Instant.EPOCH);
        edu.scnu.campuswall.types.paging.PagePositionVO cursor = new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, Instant.EPOCH, "n");
        when(notices.list("user", "like", false, 1, 20, null)).thenReturn(new PageVO<>(List.of(event), true, cursor));
        when(profiles.getMany(List.of("a"))).thenReturn(Map.of("a", new ProfileEntity("a", "A", "", "verified", "")));
        when(posts.findMany(List.of("deleted"))).thenReturn(List.of());
        PageVO<edu.scnu.campuswall.cases.community.model.NotificationView> result = views.notifications("user", "like", false, 1, 20, null);
        assertNull(result.items().get(0).post());
        assertEquals(cursor, result.nextCursor());
        assertTrue(result.hasMore());
        verify(profiles).getMany(List.of("a"));
        verify(posts).findMany(List.of("deleted"));
        verify(posts, never()).find(org.mockito.ArgumentMatchers.anyString());
        when(notices.list("user", "like", false, 2, 20, cursor)).thenReturn(new PageVO<>(List.of(), false));
        assertTrue(views.notifications("user", "like", false, 2, 20, cursor).items().isEmpty());
        verifyNoInteractions(interactions);
    }

    @Test void batchesAuthorsAndReactionsIncludingReplyTargetsOutsidePage() {
        IPostService posts = mock(IPostService.class);
        IInteractionService interactions = mock(IInteractionService.class);
        IProfileService profiles = mock(IProfileService.class);
        INotificationService notices = mock(INotificationService.class);
        CommunityViewCaseImpl views = new CommunityViewCaseImpl(posts, interactions, profiles, notices);
        PostAggregate post = PostAggregate.publish("a", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", List.of(), "", "");
        CommentEntity root = new CommentEntity("root", post.id(), "a", null, null, "根", List.of(), Instant.EPOCH);
        CommentEntity reply = new CommentEntity("reply", post.id(), "b", "root", "outside", "回复", List.of(), Instant.EPOCH);
        CommentEntity outside = new CommentEntity("outside", post.id(), "a", "root", "root", "旧回复", List.of(), Instant.EPOCH);
        when(posts.get(post.id())).thenReturn(post);
        when(interactions.list(post.id(), "time", 1, 20, null)).thenReturn(new PageVO<>(List.of(new CommentThreadVO(root, List.of(reply), false, null)), false));
        when(interactions.findComments(List.of("outside"))).thenReturn(List.of(outside));
        when(profiles.getMany(org.mockito.ArgumentMatchers.anyList())).thenReturn(Map.of("a", new ProfileEntity("a", "A", "", "verified", ""), "b", new ProfileEntity("b", "B", "", "unverified", "")));
        when(interactions.commentReactions(List.of("root", "reply"), "viewer")).thenReturn(Map.of("root", new CommentReactionVO(2, false), "reply", new CommentReactionVO(1, true)));
        PageVO<CommentView> result = views.comments(post.id(), "viewer", "time", 1, 20, null);
        assertEquals("A", result.items().get(0).replies().get(0).replyAuthor().nickname());
        assertTrue(result.items().get(0).replies().get(0).replyToPostAuthor());
        assertTrue(result.items().get(0).replies().get(0).reaction().liked());
        verify(profiles, never()).get(org.mockito.ArgumentMatchers.anyString());
        verify(interactions, never()).commentReaction(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
        verify(interactions).findComments(List.of("outside"));
    }
}
