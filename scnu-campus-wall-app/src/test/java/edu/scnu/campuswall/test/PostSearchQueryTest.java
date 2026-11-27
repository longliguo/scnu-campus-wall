package edu.scnu.campuswall.test;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.post.adapter.port.IPostSearchPort;
import edu.scnu.campuswall.domain.post.model.entity.PostSearchHitEntity;
import edu.scnu.campuswall.infrastructure.adapter.repository.MysqlPostRepository;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IPostDao;
import edu.scnu.campuswall.infrastructure.dao.ITaskDao;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.post.model.aggregate.PostAggregate;
import org.junit.jupiter.api.Test;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
        PageCursor first = new PageCursor(0, 0, TIME, "p2");
        PageCursor last = new PageCursor(0, 0, TIME, "p1");
        when(search.search("测试", null, null, 0L, 3, null)).thenReturn(List.of(
                new PostSearchHitEntity("p2", first), new PostSearchHitEntity("gone", new PageCursor(0,0,TIME,"gone")),
                new PostSearchHitEntity("p1", last)));
        when(search.search("测试", null, null, 0L, 3, last)).thenReturn(List.of(
                new PostSearchHitEntity("p3", new PageCursor(0,0,TIME,"p3"))));
        when(posts.findVisibleByIds(eq(List.of("p2","gone","p1")), isNull(), isNull()))
                .thenReturn(List.of(row("p1"), row("p2")));
        when(posts.findVisibleByIds(eq(List.of("p3")), isNull(), isNull())).thenReturn(List.of(row("p3")));
        when(posts.media(anyList())).thenReturn(List.of());
        MysqlPostRepository repository =
                new MysqlPostRepository(mock(CampusIds.class), posts, mock(ITaskDao.class), search);
        PageVO<PostAggregate> page = repository.list(null, "测试", null, 1, 2, null);
        assertEquals(List.of("p2", "p1"), page.items().stream().map(post -> post.id()).toList());
        assertTrue(page.hasMore());
        assertEquals(last.encode(), page.nextCursor());
        verify(posts, never()).page(any(), any(), anyBoolean(), anyInt(), anyLong(), any());
        verify(posts).media(List.of("p2", "p1"));
    }

    @Test
    void returnsEmptyLastPageWithoutCallingSqlFulltextOrMedia() {
        IPostDao posts = mock(IPostDao.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        PageCursor cursor = new PageCursor(0,0,TIME,"p1");
        when(search.search("测试", null, null, 0L, 21, cursor)).thenReturn(List.of());
        MysqlPostRepository repository =
                new MysqlPostRepository(mock(CampusIds.class), posts, mock(ITaskDao.class), search);
        PageVO<PostAggregate> page = repository.list(null,"测试",null,99999,20,cursor);
        assertTrue(page.items().isEmpty());
        assertFalse(page.hasMore());
        assertNull(page.nextCursor());
        verifyNoInteractions(posts);
    }

    @Test
    void boundsStaleHitScanningAndKeepsBatchesFullAfterCollectingAPage() {
        IPostDao posts = mock(IPostDao.class);
        IPostSearchPort search = mock(IPostSearchPort.class);
        AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        when(search.search(eq("测试"), isNull(), isNull(), anyLong(), anyInt(), any()))
                .thenAnswer(invocation -> {
                    int batch = calls.getAndIncrement();
                    if (batch >= 10) {
                        return List.of();
                    }
                    return java.util.stream.IntStream.range(0, 21).mapToObj(index -> {
                        String id = batch == 0 && index < 20 ? "p" + index : "gone" + batch + "-" + index;
                        return new PostSearchHitEntity(id, new PageCursor(0, 0, TIME, id));
                    }).toList();
                });
        when(posts.findVisibleByIds(anyList(), isNull(), isNull())).thenAnswer(invocation -> {
            List<String> ids = invocation.getArgument(0);
            return ids.stream().filter(id -> id.startsWith("p")).map(PostSearchQueryTest::row).toList();
        });
        MysqlPostRepository repository =
                new MysqlPostRepository(mock(CampusIds.class), posts, mock(ITaskDao.class), search);
        assertThrows(edu.scnu.campuswall.types.exception.SearchUnavailableException.class,
                () -> repository.list(null, "测试", null, 1, 20, null));
        verify(search, times(10)).search(eq("测试"), isNull(), isNull(), anyLong(), eq(21), any());
        verify(posts, never()).media(anyList());
    }

    private static Map<String,Object> row(String id) {
        return Map.of("id",id,"user_code","u1","code","life","content","测试", "is_pinned",false,
                "pin_order",0L,"create_time", Timestamp.from(TIME),"view_count",99L);
    }
}
