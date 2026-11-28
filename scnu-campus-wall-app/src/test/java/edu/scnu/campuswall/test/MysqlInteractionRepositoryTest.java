package edu.scnu.campuswall.test;

import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlInteractionRepository;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IInteractionDao;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MysqlInteractionRepositoryTest {
    private final CampusIds ids = mock(CampusIds.class);
    private final IInteractionDao dao = mock(IInteractionDao.class);
    private final MysqlInteractionRepository repository =
            new MysqlInteractionRepository(ids, dao);

    @Test
    void postLikesPreserveIdempotenceAndOnlyChangePostLikes() {
        when(ids.userId("actor")).thenReturn("user-id");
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
        when(ids.userId("actor")).thenReturn("user-id");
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
        when(ids.userId("actor")).thenReturn("user-id");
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
