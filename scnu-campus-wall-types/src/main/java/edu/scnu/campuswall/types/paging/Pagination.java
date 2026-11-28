package edu.scnu.campuswall.types.paging;

import edu.scnu.campuswall.types.exception.BusinessException;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/** 分页参数计算和内存适配器使用的分页算法，不决定业务筛选和排序值。 */
public final class Pagination {
    private Pagination() {}

    public static long offset(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw BusinessException.invalid("页码至少为 1，每页最多 100 条");
        }
        return (long) (page - 1) * size;
    }

    public static <T> PageVO<T> seek(Stream<T> items, PagePositionVO cursor, int page, int size,
                                    Function<T, PagePositionVO> key) {
        long offset = offset(page, size);
        List<T> rows = items.filter((T item) -> cursor == null || key.apply(item).compareTo(cursor) < 0)
                .sorted(Comparator.comparing(key).reversed())
                .skip(cursor == null ? offset : 0).limit(size + 1L).toList();
        List<T> result = rows.subList(0, Math.min(size, rows.size()));
        boolean hasMore = rows.size() > size;
        return new PageVO<>(result, hasMore, hasMore ? key.apply(result.get(size - 1)) : null);
    }

    public static <T> PageVO<T> slice(List<T> all, int page, int size) {
        int start = (int) Math.min(offset(page, size), all.size());
        int end = start + Math.min(size, all.size() - start);
        return new PageVO<>(all.subList(start, end), end < all.size());
    }
}
