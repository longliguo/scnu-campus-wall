package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.community.impl.PostViewCaseImpl;
import edu.scnu.campuswall.cases.community.model.PostView;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.profile.model.entity.ProfileEntity;
import edu.scnu.campuswall.domain.profile.service.IProfileService;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class PostViewCaseTest {
    @Test
    void batchesOnlyCurrentPageAuthorsAndPreservesPostOrderAndCursor() {
        IProfileService profiles = mock(IProfileService.class);
        IInteractionService interactions = mock(IInteractionService.class);
        PostViewCaseImpl views = new PostViewCaseImpl(profiles, interactions);
        List<PostAggregate> posts = IntStream.range(0, 20).mapToObj((int index) ->
                PostAggregate.publish(index % 2 == 0 ? "a" : "b", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "正文", List.of(), "", "")).toList();
        when(profiles.getMany(List.of("a", "b"))).thenReturn(Map.of(
                "a", new ProfileEntity("a", "同学甲", "", "unverified", ""),
                "b", new ProfileEntity("b", "同学乙", "", "unverified", "")));
        PageVO<PostView> result = views.page(new PageVO<>(posts, true, new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, java.time.Instant.EPOCH, "next")), "viewer");
        assertEquals(posts, result.items().stream().map(PostView::post).toList());
        assertEquals(new edu.scnu.campuswall.types.paging.PagePositionVO(0, 0, java.time.Instant.EPOCH, "next"), result.nextCursor());
        assertTrue(result.hasMore());
        verify(profiles).getMany(List.of("a", "b"));
        verify(profiles, never()).get(anyString());
        verify(interactions).statuses(posts.stream().map(PostAggregate::id).toList(), "viewer");
    }

    @Test
    void handlesSystemAuthorAndEmptyLastPage() {
        IProfileService profiles = mock(IProfileService.class);
        IInteractionService interactions = mock(IInteractionService.class);
        PostViewCaseImpl views = new PostViewCaseImpl(profiles, interactions);
        assertTrue(views.page(new PageVO<>(List.of(), false), null).items().isEmpty());
        verifyNoInteractions(profiles, interactions);
        PostAggregate system = PostAggregate.publish("campus", new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true), "公告", List.of(), "", "");
        PageVO<PostView> result = views.page(new PageVO<>(List.of(system), false), null);
        assertNull(result.items().get(0).author());
        verify(profiles, never()).get(anyString());
    }
}
