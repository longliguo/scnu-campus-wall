package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlInteractionRepository;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MysqlInteractionRepositoryTest {
    private final IMediaDao mediaIds = mock(IMediaDao.class);
    private final IProfileDao ids = mock(IProfileDao.class);
    private final IInteractionDao dao = mock(IInteractionDao.class);
    private final MysqlInteractionRepository repository =
            new MysqlInteractionRepository(ids, mediaIds, dao);

    @Test
    void batchesCommentReactionsAndSkipsEmptyQueries() {
        when(ids.getUserIdByCode("viewer")).thenReturn("user-id");
        when(dao.countCommentLikesByIds(java.util.List.of("b", "a"))).thenReturn(java.util.List.of(2L, 0L));
        when(dao.listLikedCommentIdsByUserId(java.util.List.of("b", "a"), "user-id")).thenReturn(java.util.List.of("b"));
        java.util.Map<String, edu.scnu.campuswall.domain.post.model.valobj.CommentReactionVO> result = repository.commentReactions(java.util.List.of("b", "a"), "viewer");
        assertEquals(2, result.get("b").likes());
        assertTrue(result.get("b").liked());
        assertEquals(0, result.get("a").likes());
        assertFalse(result.get("a").liked());
        assertTrue(repository.commentReactions(java.util.List.of(), null).isEmpty());
        assertTrue(repository.findComments(java.util.List.of()).isEmpty());
        verify(dao).countCommentLikesByIds(java.util.List.of("b", "a"));
        verify(dao).listLikedCommentIdsByUserId(java.util.List.of("b", "a"), "user-id");
        verifyNoMoreInteractions(dao);
    }

    @Test
    void postLikesPreserveIdempotenceAndOnlyChangePostLikes() {
        when(ids.getUserIdByCode("actor")).thenReturn("user-id");
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("数据库不可用");
        when(dao.insertPostLike("post", "user-id")).thenReturn(1, 0)
                .thenThrow(new DuplicateKeyException("关系已存在")).thenThrow(failure);
        when(dao.deletePostLike("post", "user-id")).thenReturn(1, 0);

        assertTrue(repository.setLike("post", "actor", true));
        assertFalse(repository.setLike("post", "actor", true));
        assertFalse(repository.setLike("post", "actor", true));
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> repository.setLike("post", "actor", true)));
        assertTrue(repository.setLike("post", "actor", false));
        assertFalse(repository.setLike("post", "actor", false));
        verify(dao, times(4)).insertPostLike("post", "user-id");
        verify(dao, times(2)).deletePostLike("post", "user-id");
        verifyNoMoreInteractions(dao);
    }

    @Test
    void favoritesPreserveIdempotenceAndOnlyChangeFavorites() {
        when(ids.getUserIdByCode("actor")).thenReturn("user-id");
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("数据库不可用");
        when(dao.insertPostFavorite("post", "user-id")).thenReturn(1, 0)
                .thenThrow(new DuplicateKeyException("关系已存在")).thenThrow(failure);
        when(dao.deletePostFavorite("post", "user-id")).thenReturn(1, 0);

        assertTrue(repository.setFavorite("post", "actor", true));
        assertFalse(repository.setFavorite("post", "actor", true));
        assertFalse(repository.setFavorite("post", "actor", true));
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> repository.setFavorite("post", "actor", true)));
        assertTrue(repository.setFavorite("post", "actor", false));
        assertFalse(repository.setFavorite("post", "actor", false));
        verify(dao, times(4)).insertPostFavorite("post", "user-id");
        verify(dao, times(2)).deletePostFavorite("post", "user-id");
        verifyNoMoreInteractions(dao);
    }

    @Test
    void commentLikesPreserveIdempotenceAndOnlyChangeCommentLikes() {
        when(ids.getUserIdByCode("actor")).thenReturn("user-id");
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("数据库不可用");
        when(dao.insertCommentLike("comment", "user-id")).thenReturn(1, 0)
                .thenThrow(new DuplicateKeyException("关系已存在")).thenThrow(failure);
        when(dao.deleteCommentLike("comment", "user-id")).thenReturn(1, 0);

        assertTrue(repository.setCommentLike("comment", "actor", true));
        assertFalse(repository.setCommentLike("comment", "actor", true));
        assertFalse(repository.setCommentLike("comment", "actor", true));
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class,
                () -> repository.setCommentLike("comment", "actor", true)));
        assertTrue(repository.setCommentLike("comment", "actor", false));
        assertFalse(repository.setCommentLike("comment", "actor", false));
        verify(dao, times(4)).insertCommentLike("comment", "user-id");
        verify(dao, times(2)).deleteCommentLike("comment", "user-id");
        verifyNoMoreInteractions(dao);
    }
}
