package edu.scnu.campuswall.test;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlPostRepository;
import edu.scnu.campuswall.domain.post.service.impl.PostQueryServiceImpl;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import edu.scnu.campuswall.infrastructure.dao.po.PostPO;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PostSearchQueryTest {
    private static final Instant TIME = Instant.parse("2026-11-27T00:00:00.123456Z");

    @Test
    void searchesEsHydratesInEsOrderAndFillsRemovedHoles() {
        IPostDao posts = mock(IPostDao.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        PagePositionVO first = new PagePositionVO(0, 0, TIME, "p2");
        PagePositionVO last = new PagePositionVO(0, 0, TIME, "p1");
        when(search.search("测试", null, null, 0L, 3, null)).thenReturn(List.of(
                new PostSearchHitEntity("p2", first), new PostSearchHitEntity("gone", new PagePositionVO(0,0,TIME,"gone")),
                new PostSearchHitEntity("p1", last)));
        when(search.search("测试", null, null, 0L, 3, last)).thenReturn(List.of(
                new PostSearchHitEntity("p3", new PagePositionVO(0,0,TIME,"p3"))));
        when(posts.listVisiblePostsByIds(eq(List.of("p2","gone","p1")), isNull(), isNull()))
                .thenReturn(List.of(row("p1"), row("p2")));
        when(posts.listVisiblePostsByIds(eq(List.of("p3")), isNull(), isNull())).thenReturn(List.of(row("p3")));
        when(posts.listPostMediaByPostIds(anyList())).thenReturn(List.of());
        MysqlPostRepository repository =
                repository(posts);
        PostQueryServiceImpl query = new PostQueryServiceImpl(repository, search);
        PageVO<PostAggregate> page = query.list(null, "测试", null, 1, 2, null);
        assertEquals(List.of("p2", "p1"), page.items().stream().map((PostAggregate post) -> post.id()).toList());
        assertTrue(page.hasMore());
        assertEquals(last, page.nextCursor());
        verify(posts, never()).listPosts(any(), any(), anyBoolean(), anyInt(), anyLong(), any());
        verify(posts).listPostMediaByPostIds(List.of("p1", "p2"));
        verify(posts).listPostMediaByPostIds(List.of("p3"));
    }

    @Test
    void returnsEmptyLastPageWithoutCallingSqlFulltextOrMedia() {
        IPostDao posts = mock(IPostDao.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        PagePositionVO cursor = new PagePositionVO(0,0,TIME,"p1");
        when(search.search("测试", null, null, 0L, 21, cursor)).thenReturn(List.of());
        MysqlPostRepository repository =
                repository(posts);
        PostQueryServiceImpl query = new PostQueryServiceImpl(repository, search);
        PageVO<PostAggregate> page = query.list(null,"测试",null,99999,20,cursor);
        assertTrue(page.items().isEmpty());
        assertFalse(page.hasMore());
        assertNull(page.nextCursor());
        verify(posts, never()).listVisiblePostsByIds(anyList(), any(), any());
        verify(posts, never()).listPostMediaByPostIds(anyList());
    }

    @Test
    void boundsStaleHitScanningAndKeepsBatchesFullAfterCollectingAPage() {
        IPostDao posts = mock(IPostDao.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        when(search.search(eq("测试"), isNull(), isNull(), anyLong(), anyInt(), any()))
                .thenAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
                    int batch = calls.getAndIncrement();
                    if (batch >= 10) {
                        return List.of();
                    }
                    return java.util.stream.IntStream.range(0, 21).mapToObj((int index) -> {
                        String id = batch == 0 && index < 20 ? "p" + index : "gone" + batch + "-" + index;
                        return new PostSearchHitEntity(id, new PagePositionVO(0, 0, TIME, id));
                    }).toList();
                });
        when(posts.listVisiblePostsByIds(anyList(), isNull(), isNull())).thenAnswer((org.mockito.invocation.InvocationOnMock invocation) -> {
            List<String> ids = invocation.getArgument(0);
            return ids.stream().filter((String id) -> id.startsWith("p")).map(PostSearchQueryTest::row).toList();
        });
        MysqlPostRepository repository =
                repository(posts);
        PostQueryServiceImpl query = new PostQueryServiceImpl(repository, search);
        assertThrows(edu.scnu.campuswall.domain.post.exception.SearchUnavailableException.class,
                () -> query.list(null, "测试", null, 1, 20, null));
        verify(search, times(10)).search(eq("测试"), isNull(), isNull(), anyLong(), eq(21), any());
        verify(posts).listPostMediaByPostIds(java.util.stream.IntStream.range(0, 20).mapToObj((int index) -> "p" + index).toList());
    }

    @Test
    void listsWithoutKeywordWithoutCallingSearch() {
        edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository repository =
                mock(edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        PostQueryServiceImpl query = new PostQueryServiceImpl(repository, search);
        PageVO<PostAggregate> expected = new PageVO<PostAggregate>(List.of(), false);
        when(repository.list(null, null, 1, 20, null)).thenReturn(expected);
        assertSame(expected, query.list(null, "", null, 1, 20, null));
        verifyNoInteractions(search);
    }

    @Test
    void usesCursorForNextPageAndRejectsDeepOffsetBeforeRemoteCalls() {
        edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository repository =
                mock(edu.scnu.campuswall.domain.post.adapter.repository.IPostRepository.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        PostQueryServiceImpl query = new PostQueryServiceImpl(repository, search);
        assertThrows(edu.scnu.campuswall.types.exception.BusinessException.class,
                () -> query.list(null, "测试", null, 501, 20, null));
        verifyNoInteractions(search, repository);
        PagePositionVO cursor = new PagePositionVO(0, 0, TIME, "last");
        when(search.search("测试", null, null, 0L, 21, cursor)).thenReturn(List.of());
        assertFalse(query.list(null, "测试", null, 501, 20, cursor).hasMore());
        verify(search).search("测试", null, null, 0L, 21, cursor);
    }

    @Test
    void localKeywordQueryKeepsStableCursorPagesAndFiltersBeforePaging() {
        edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository repository =
                new edu.scnu.campuswall.infrastructure.adapter.repository.LocalPostRepository(
                        new edu.scnu.campuswall.infrastructure.adapter.repository.LocalInteractionRepository());
        for (int index = 0; index < 45; index++) {
            repository.insert(new PostAggregate(String.format("p%02d", index), "u1",
                    new edu.scnu.campuswall.domain.post.model.valobj.CategoryVO("life", "分享生活", true),
                    index % 2 == 0 ? "校园测试" : "无关内容", List.of(), "", "", false, 0,
                    TIME.plusSeconds(index), 0, false));
        }
        PostQueryServiceImpl query = new PostQueryServiceImpl(repository,
                new edu.scnu.campuswall.test.support.MemoryPostSearchPort(repository));
        PageVO<PostAggregate> first = query.list(null, "测试", "u1", 1, 20, null);
        assertEquals(20, first.items().size());
        assertEquals("p44", first.items().get(0).id());
        assertTrue(first.hasMore());
        PageVO<PostAggregate> last = query.list(null, "测试", "u1", 2, 20, first.nextCursor());
        assertEquals(List.of("p04", "p02", "p00"), last.items().stream().map(PostAggregate::id).toList());
        assertFalse(last.hasMore());
        assertNull(last.nextCursor());
        assertTrue(query.list(null, "不存在", "u1", 1, 20, null).items().isEmpty());
    }

    private static MysqlPostRepository repository(IPostDao posts) {
        IProfileDao users = mock(IProfileDao.class);
        edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO user = new edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO();
        user.setId("user-id");
        user.setUserCode("u1");
        when(users.listUsersByIds(List.of("user-id"))).thenReturn(List.of(user));
        edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO category = new edu.scnu.campuswall.infrastructure.dao.po.PostCategoryPO();
        category.setId("category-id");
        category.setCode("life");
        category.setLabel("分享生活");
        category.setPublishable(true);
        when(posts.listCategoriesByIds(List.of("category-id"))).thenReturn(List.of(category));
        return new MysqlPostRepository(users, mock(IMediaDao.class), posts, mock(ITaskDao.class));
    }

    private static PostPO row(String id) {
        PostPO row = new PostPO();
        row.setId(id);
        row.setAuthorId("user-id");
        row.setCategoryId("category-id");
        row.setContent("测试");
        row.setPinned(false);
        row.setPinOrder(0L);
        row.setCreateTime(TIME);
        row.setViewCount(99L);
        return row;
    }
}
