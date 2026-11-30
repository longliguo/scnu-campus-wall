package edu.scnu.campuswall.test;

import edu.scnu.campuswall.cases.community.impl.ContentRemovalCaseImpl;
import edu.scnu.campuswall.domain.profile.service.IProfileRemovalService;
import edu.scnu.campuswall.domain.post.adapter.repository.IPostRemovalRepository;
import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;
import edu.scnu.campuswall.domain.post.service.IInteractionService;
import edu.scnu.campuswall.domain.post.service.IPostService;
import edu.scnu.campuswall.domain.post.service.IPostRemovalService;
import edu.scnu.campuswall.domain.post.service.impl.PostRemovalServiceImpl;
import edu.scnu.campuswall.domain.notification.service.INotificationRemovalService;
import edu.scnu.campuswall.types.exception.BusinessException;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ContentRemovalTest {
    @Test
    void categoryWithActivePostsCannotBeDeleted() {
        IPostRemovalRepository repository = mock(IPostRemovalRepository.class);
        when(repository.lockCategory("life")).thenReturn(true);
        when(repository.countActivePosts("life")).thenReturn(1L);
        PostRemovalServiceImpl service = new PostRemovalServiceImpl(repository, mock(IInteractionService.class));
        assertThrows(BusinessException.class, () -> service.removeCategory("life"));
        verify(repository, never()).removeCategory(anyString());
        when(repository.countActivePosts("life")).thenReturn(0L);
        service.removeCategory("life");
        verify(repository).removeCategory("life");
    }

    @Test
    void missingCategoryIsRejected() {
        PostRemovalServiceImpl service = new PostRemovalServiceImpl(mock(IPostRemovalRepository.class), mock(IInteractionService.class));
        assertEquals(BusinessException.Kind.MISSING,
                assertThrows(BusinessException.class, () -> service.removeCategory("missing")).kind());
    }

    @Test
    void commentDeletionRejectsOtherAuthors() {
        IInteractionService interactions = mock(IInteractionService.class);
        IPostRemovalRepository repository = mock(IPostRemovalRepository.class);
        when(interactions.requireComment("post", "comment")).thenReturn(
                new CommentEntity("comment", "post", "author", null, null, "内容", List.of(), Instant.EPOCH));
        PostRemovalServiceImpl service = new PostRemovalServiceImpl(repository, interactions);
        assertEquals(BusinessException.Kind.FORBIDDEN,
                assertThrows(BusinessException.class, () -> service.removeComment("post", "comment", "other")).kind());
        verifyNoInteractions(repository);
        service.removeComment("post", "comment", "author");
        verify(repository).removeCommentTree("post", "comment");
    }

    @Test
    void userRemovalProcessesNextBatchBeforeRemovingIdentity() {
        IProfileRemovalService profiles = mock(IProfileRemovalService.class);
        IPostRemovalService content = mock(IPostRemovalService.class);
        INotificationRemovalService notifications = mock(INotificationRemovalService.class);
        List<String> first = IntStream.range(0, 200).mapToObj((int value) -> "p" + value).toList();
        when(content.removeAuthorContent("user", "")).thenReturn(first);
        when(content.removeAuthorContent("user", "p199")).thenReturn(List.of("last"));
        new ContentRemovalCaseImpl(profiles, content, mock(IPostService.class), notifications).removeUser("user");
        org.mockito.InOrder order = inOrder(profiles, content, notifications);
        order.verify(profiles).lockUser("user");
        order.verify(content).removeAuthorContent("user", "");
        order.verify(content).removeAuthorContent("user", "p199");
        order.verify(notifications).removeDeletedContent("last");
        order.verify(notifications).removeUser("user");
        order.verify(profiles).removeUser("user");
    }

    @Test
    void failingContentRemovalDoesNotRemoveIdentity() {
        IProfileRemovalService profiles = mock(IProfileRemovalService.class);
        IPostRemovalService content = mock(IPostRemovalService.class);
        doThrow(new IllegalStateException("删除失败")).when(content).removeAuthorContent("user", "");
        ContentRemovalCaseImpl service = new ContentRemovalCaseImpl(profiles, content,
                mock(IPostService.class), mock(INotificationRemovalService.class));
        assertThrows(IllegalStateException.class, () -> service.removeUser("user"));
        verify(profiles, never()).removeUser(anyString());
    }
}
