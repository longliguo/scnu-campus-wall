package edu.scnu.campuswall.test;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.test.support.MemoryPagination;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class PaginationTest {
    @Test
    void paginatesStableSortPositionsThroughFirstNextLastAndEmptyPages() {
        List<PagePositionVO> rows = IntStream.range(0, 45).mapToObj((int index) ->
                new PagePositionVO(0, index, Instant.EPOCH, "id-" + index)).toList();
        PageVO<PagePositionVO> first = MemoryPagination.seek(rows.stream(), null, 1, 20, Function.identity());
        PageVO<PagePositionVO> second = MemoryPagination.seek(rows.stream(), first.nextCursor(), 2, 20, Function.identity());
        PageVO<PagePositionVO> last = MemoryPagination.seek(rows.stream(), second.nextCursor(), 3, 20, Function.identity());
        assertEquals(rows.get(44), first.items().get(0));
        assertEquals(rows.get(25), first.nextCursor());
        assertEquals(rows.get(24), second.items().get(0));
        assertEquals(5, last.items().size());
        assertFalse(last.hasMore());
        assertNull(last.nextCursor());
        assertTrue(MemoryPagination.seek(rows.stream(), rows.get(0), 4, 20, Function.identity()).items().isEmpty());
        assertEquals(last.items(), MemoryPagination.slice(rows.stream().sorted(java.util.Comparator.reverseOrder()).toList(), 3, 20).items());
    }

    @Test
    void ordersByPriorityThenRankThenTimeThenIdentity() {
        PagePositionVO low = new PagePositionVO(0, 999, Instant.MAX, "z");
        PagePositionVO high = new PagePositionVO(1, 0, Instant.EPOCH, "a");
        assertTrue(high.compareTo(low) > 0);
        assertTrue(new PagePositionVO(0, 1, Instant.EPOCH, "a")
                .compareTo(new PagePositionVO(0, 0, Instant.MAX, "z")) > 0);
        assertTrue(new PagePositionVO(0, 0, Instant.EPOCH, "b")
                .compareTo(new PagePositionVO(0, 0, Instant.EPOCH, "a")) > 0);
        assertThrows(BusinessException.class, () -> Pagination.offset(0, 20));
        assertThrows(BusinessException.class, () -> Pagination.offset(1, 101));
    }
}
