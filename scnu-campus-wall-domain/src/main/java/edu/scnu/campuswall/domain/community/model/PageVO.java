package edu.scnu.campuswall.domain.community.model;

import java.util.List;

public record PageVO<T>(List<T> items, boolean hasMore, String nextCursor) {
    public PageVO(List<T> items, boolean hasMore) {
        this(items, hasMore, null);
    }

    public static <T> PageVO<T> seek(java.util.stream.Stream<T> items, PageCursor cursor, int page, int size,
                                     java.util.function.Function<T, PageCursor> key) {
        long offset = offset(page, size);
        List<T> rows = items.filter(item -> cursor == null || key.apply(item).compareTo(cursor) < 0)
                .sorted(java.util.Comparator.comparing(key).reversed())
                .skip(cursor == null ? offset : 0).limit(size + 1L).toList();
        List<T> result = rows.subList(0, Math.min(size, rows.size()));
        boolean hasMore = rows.size() > size;
        return new PageVO<>(result, hasMore, hasMore ? key.apply(result.get(size - 1)).encode() : null);
    }
    public static long offset(int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw CommunityException.invalid("页码至少为 1，每页最多 100 条");
        }
        return (long) (page - 1) * size;
    }

    public static <T> PageVO<T> slice(List<T> all, int page, int size) {
        int start = (int) Math.min(offset(page, size), all.size());
        int end = start + Math.min(size, all.size() - start);
        return new PageVO<>(all.subList(start, end), end < all.size());
    }
}
