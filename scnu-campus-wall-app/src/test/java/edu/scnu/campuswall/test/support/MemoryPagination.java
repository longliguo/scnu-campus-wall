package edu.scnu.campuswall.test.support;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/** 内存测试仓储的分页算法。 */
public final class MemoryPagination {
    private MemoryPagination() {}

    public static <T> PageVO<T> seek(Stream<T> items, PagePositionVO cursor, int page, int size,
                                    Function<T, PagePositionVO> key) {
        long offset = Pagination.offset(page, size);
        List<T> rows = items.filter((T item) -> cursor == null || key.apply(item).compareTo(cursor) < 0)
                .sorted(Comparator.comparing(key).reversed())
                .skip(cursor == null ? offset : 0).limit(size + 1L).toList();
        List<T> result = rows.subList(0, Math.min(size, rows.size()));
        boolean hasMore = rows.size() > size;
        return new PageVO<>(result, hasMore, hasMore ? key.apply(result.get(size - 1)) : null);
    }

    public static <T> PageVO<T> slice(List<T> all, int page, int size) {
        int start = (int) Math.min(Pagination.offset(page, size), all.size());
        int end = start + Math.min(size, all.size() - start);
        return new PageVO<>(all.subList(start, end), end < all.size());
    }
    public static <T> edu.scnu.campuswall.types.paging.NumberedPageVO<T> numbered(Stream<T> items, int page, int size,
                                    Function<T, PagePositionVO> key) {
        List<T> rows = items.sorted(Comparator.comparing(key).reversed()).toList();
        return new edu.scnu.campuswall.types.paging.NumberedPageVO<>(
                rows.stream().skip(Pagination.offset(page, size)).limit(size).toList(), rows.size());
    }
}
