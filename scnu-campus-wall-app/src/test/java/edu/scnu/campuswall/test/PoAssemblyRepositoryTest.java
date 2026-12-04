package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.domain.post.model.valobj.CommentThreadVO;
import edu.scnu.campuswall.domain.post.model.valobj.InteractionVO;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlInteractionRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlNotificationRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlPostRepository;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlPostSearchSyncRepository;
import edu.scnu.campuswall.infrastructure.dao.*;
import edu.scnu.campuswall.infrastructure.dao.po.*;
import edu.scnu.campuswall.types.paging.PageVO;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PoAssemblyRepositoryTest {
    private static final Instant TIME = Instant.parse("2026-11-29T00:00:00.123456Z");

    @Test
    void favoritesKeepRelationshipOrderAndCursorWhileHydratingOnlyCurrentPage() {
        IProfileDao users = mock(IProfileDao.class);
        IPostDao posts = mock(IPostDao.class);
        IMediaDao media = mock(IMediaDao.class);
        when(users.getUserIdByCode("viewer")).thenReturn("viewer-id");
        when(posts.listFavoritePostsByUserId("viewer-id", 3, 0, null)).thenReturn(List.of(
                favorite("f3", "p1", TIME), favorite("f2", "p2", TIME.minusSeconds(1)),
                favorite("f1", "p3", TIME.minusSeconds(2))));
        when(posts.listVisiblePostsByIds(List.of("p1", "p2"), null, null))
                .thenReturn(List.of(post("p2"), post("p1")));
        when(users.listUsersByIds(List.of("author-id"))).thenReturn(List.of(user()));
        when(posts.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of(category()));
        PostMediaPO relation = new PostMediaPO();
        relation.setPostId("p1");
        relation.setMediaId("media-id");
        when(posts.listPostMediaByPostIds(List.of("p2", "p1"))).thenReturn(List.of(relation));
        when(media.listMediaByIds(List.of("media-id"))).thenReturn(List.of(media()));

        PageVO<PostAggregate> page = new MysqlPostRepository(users, media, posts, mock(ITaskDao.class))
                .favorites("viewer", 1, 2, null);
        assertEquals(List.of("p1", "p2"), page.items().stream().map(PostAggregate::id).toList());
        assertEquals("author-code", page.items().get(0).authorId());
        assertEquals("life", page.items().get(0).category().code());
        assertEquals("数据库中的分类新名称", page.items().get(0).category().label());
        assertEquals(List.of("media-code"), page.items().get(0).images());
        assertTrue(page.hasMore());
        assertEquals("f2", page.nextCursor().id());
        assertEquals(TIME.minusSeconds(1), page.nextCursor().time());
        verify(posts).listVisiblePostsByIds(List.of("p1", "p2"), null, null);
        verify(users).listUsersByIds(List.of("author-id"));
        verify(media).listMediaByIds(List.of("media-id"));
    }

    @Test
    void statisticsUseBoundedScalarBatchesIncludingZeroCountsAndAnonymousViewers() {
        IProfileDao users = mock(IProfileDao.class);
        IInteractionDao dao = mock(IInteractionDao.class);
        List<String> ids = IntStream.range(0, 100).mapToObj((int index) -> "p" + index).toList();
        when(dao.countPostLikesByPostIds(ids)).thenReturn(IntStream.range(0, 100).mapToObj((int index) -> (long) index).toList());
        when(dao.countCommentsByPostIds(ids)).thenReturn(java.util.Collections.nCopies(100, 0L));
        when(users.getUserIdByCode("viewer")).thenReturn("viewer-id");
        when(dao.listLikedPostIdsByUserId(ids, "viewer-id")).thenReturn(List.of("p99"));
        when(dao.listFavoritePostIdsByUserId(ids, "viewer-id")).thenReturn(List.of("p0"));
        MysqlInteractionRepository repository = new MysqlInteractionRepository(users, mock(IMediaDao.class), dao);
        Map<String, InteractionVO> values = repository.statuses(ids, "viewer");
        assertEquals(100, values.size());
        assertEquals(new InteractionVO(0, 0, false, true), values.get("p0"));
        assertEquals(new InteractionVO(99, 0, true, false), values.get("p99"));
        verify(dao).countPostLikesByPostIds(ids);
        verify(dao).countCommentsByPostIds(ids);
        verify(dao).listLikedPostIdsByUserId(ids, "viewer-id");
        verify(dao).listFavoritePostIdsByUserId(ids, "viewer-id");
        verifyNoMoreInteractions(dao);
        clearInvocations(dao, users);
        assertFalse(repository.statuses(ids, null).get("p99").liked());
        verifyNoInteractions(users);
        verify(dao).countPostLikesByPostIds(ids);
        verify(dao).countCommentsByPostIds(ids);
        verifyNoMoreInteractions(dao);
        clearInvocations(dao);
        assertTrue(repository.statuses(List.of(), null).isEmpty());
        verifyNoInteractions(dao);
    }

    @Test
    void commentPreviewsShareBatchedUsersAndMediaWithoutAddingHeatToPo() {
        IProfileDao users = mock(IProfileDao.class);
        IMediaDao media = mock(IMediaDao.class);
        IInteractionDao dao = mock(IInteractionDao.class);
        when(dao.listRootCommentsByPostId("post", true, 2, 0, null))
                .thenReturn(List.of(comment("root", null), comment("next-root", null)));
        when(dao.listReplyPreviewsByRootIds("post", List.of("root"), 4))
                .thenReturn(List.of(comment("r1", "root"), comment("r2", "root"),
                        comment("r3", "root"), comment("r4", "root")));
        when(users.listUsersByIds(List.of("author-id"))).thenReturn(List.of(user()));
        when(media.listMediaByIds(List.of("media-id"))).thenReturn(List.of(media()));
        when(dao.countCommentHeatById("root")).thenReturn(42L);
        PageVO<CommentThreadVO> page = new MysqlInteractionRepository(users, media, dao)
                .commentThreads("post", true, 1, 1, null);
        CommentThreadVO thread = page.items().get(0);
        assertEquals("author-code", thread.root().authorId());
        assertEquals(List.of("media-code"), thread.root().images());
        assertEquals(3, thread.replies().size());
        assertTrue(thread.repliesHasMore());
        assertEquals("r3", thread.repliesNextCursor().id());
        assertEquals(42L, page.nextCursor().rank());
        verify(users).listUsersByIds(List.of("author-id"));
        verify(media).listMediaByIds(List.of("media-id"));
        verifyNoMoreInteractions(users, media);
    }

    @Test
    void notificationActorsAreLoadedOnlyForTheSelectedPage() {
        IProfileDao users = mock(IProfileDao.class);
        INotificationDao dao = mock(INotificationDao.class);
        when(users.getUserIdByCode("viewer")).thenReturn("viewer-id");
        NotificationPO first = new NotificationPO();
        first.setId("n1");
        first.setActorId("author-id");
        first.setEventType("comment");
        first.setPostId("p1");
        first.setPreview("preview");
        first.setCreateTime(TIME);
        NotificationPO sentinel = new NotificationPO();
        sentinel.setId("n2");
        sentinel.setActorId("not-loaded");
        when(dao.listNotifications("viewer-id", "comment", false, 2, 0, null)).thenReturn(List.of(first, sentinel));
        when(users.listUsersByIds(List.of("author-id"))).thenReturn(List.of(user()));
        assertEquals("author-code", new MysqlNotificationRepository(users, dao)
                .findByRecipient("viewer", "comment", false, 1, 1, null).items().get(0).actor());
        verify(users).listUsersByIds(List.of("author-id"));
        verify(users, never()).listUsersByIds(List.of("author-id", "not-loaded"));
    }

    @Test
    void searchDocumentsAreAssembledFromPostUserAndCategoryTablesIncludingRemovalState() {
        ITaskDao tasks = mock(ITaskDao.class);
        IPostSearchDocumentDao documents = mock(IPostSearchDocumentDao.class);
        IProfileDao users = mock(IProfileDao.class);
        IPostDao categories = mock(IPostDao.class);
        PostPO row = post("p1");
        row.setDeleted(true);
        when(documents.listDocumentsByPostIds(List.of("p1"))).thenReturn(List.of(row));
        when(users.listUsersByIds(List.of("author-id"))).thenReturn(List.of(user()));
        when(categories.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of(category()));
        edu.scnu.campuswall.domain.post.model.entity.PostSearchDocumentEntity document =
                new MysqlPostSearchSyncRepository(tasks, documents, users, categories).documents(List.of("p1")).get(0);
        assertEquals("author-code", document.authorId());
        assertEquals("life", document.category());
        assertTrue(document.removed());
        assertEquals(TIME, document.createdAt());
        verifyNoInteractions(tasks);
    }

    @Test
    void postDetailsAndSearchHydrationExcludeMissingRequiredAssociations() {
        IProfileDao users = mock(IProfileDao.class);
        IPostDao posts = mock(IPostDao.class);
        IMediaDao media = mock(IMediaDao.class);
        when(posts.getPostById("p1", false)).thenReturn(post("p1"));
        when(posts.listVisiblePostsByIds(List.of("p1"), null, null)).thenReturn(List.of(post("p1")));
        when(posts.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of(category()));
        MysqlPostRepository repository = new MysqlPostRepository(users, media, posts, mock(ITaskDao.class));
        assertTrue(repository.find("p1").isEmpty());
        assertTrue(repository.listVisible(List.of("p1"), null, null).isEmpty());
        when(users.listUsersByIds(List.of("author-id"))).thenReturn(List.of(user()));
        when(posts.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of());
        assertTrue(repository.find("p1").isEmpty());
        verify(posts, never()).listPostMediaByPostIds(anyList());
    }

    @Test
    void missingSearchDocumentAssociationsAreExcludedInsteadOfSendingNullFields() {
        IPostSearchDocumentDao documents = mock(IPostSearchDocumentDao.class);
        IProfileDao users = mock(IProfileDao.class);
        IPostDao categories = mock(IPostDao.class);
        when(documents.listDocumentsByPostIds(List.of("p1"))).thenReturn(List.of(post("p1")));
        when(categories.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of(category()));
        MysqlPostSearchSyncRepository repository = new MysqlPostSearchSyncRepository(mock(ITaskDao.class), documents, users, categories);
        assertTrue(repository.documents(List.of("p1")).isEmpty());
        when(users.listUsersByIds(List.of("author-id"))).thenReturn(List.of(user()));
        when(categories.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of());
        assertTrue(repository.documents(List.of("p1")).isEmpty());
    }

    @Test
    void mediaWithMissingOwnerAndCommentsWithMissingAuthorRemainAbsent() {
        IProfileDao users = mock(IProfileDao.class);
        IMediaDao media = mock(IMediaDao.class);
        MediaPO row = media();
        row.setOwnerId("author-id");
        row.setObjectKey("images/image".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        when(media.getReadyMediaByCode("media-code")).thenReturn(row);
        assertTrue(new edu.scnu.campuswall.infrastructure.adapter.repository.MysqlMediaRepository(users, media, "bucket")
                .find("media-code").isEmpty());
        IInteractionDao comments = mock(IInteractionDao.class);
        when(comments.getCommentById("root")).thenReturn(comment("root", null));
        assertTrue(new MysqlInteractionRepository(users, media, comments).findComment("root").isEmpty());
    }

    private static PostPO post(String id) {
        PostPO row = new PostPO();
        row.setId(id);
        row.setAuthorId("author-id");
        row.setCategoryId("category-id");
        row.setContent("content");
        row.setPinned(false);
        row.setPinOrder(0L);
        row.setViewCount(0L);
        row.setCreateTime(TIME);
        return row;
    }

    private static PostFavoritePO favorite(String id, String postId, Instant time) {
        PostFavoritePO row = new PostFavoritePO();
        row.setId(id);
        row.setPostId(postId);
        row.setCreateTime(time);
        return row;
    }

    private static CampusUserPO user() {
        CampusUserPO row = new CampusUserPO();
        row.setId("author-id");
        row.setUserCode("author-code");
        return row;
    }

    private static PostCategoryPO category() {
        PostCategoryPO row = new PostCategoryPO();
        row.setId("category-id");
        row.setCode("life");
        row.setLabel("数据库中的分类新名称");
        row.setPublishable(true);
        return row;
    }

    private static MediaPO media() {
        MediaPO row = new MediaPO();
        row.setId("media-id");
        row.setMediaCode("media-code");
        return row;
    }

    private static CommentPO comment(String id, String rootId) {
        CommentPO row = new CommentPO();
        row.setId(id);
        row.setPostId("post");
        row.setAuthorId("author-id");
        row.setRootCommentId(rootId);
        row.setReplyToCommentId(rootId);
        row.setMediaId("media-id");
        row.setContent("content");
        row.setCreateTime(TIME);
        return row;
    }
}
