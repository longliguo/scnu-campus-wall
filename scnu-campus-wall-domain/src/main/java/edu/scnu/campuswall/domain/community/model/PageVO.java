package edu.scnu.campuswall.domain.community.model;

import java.util.List;

public record PageVO<T>(List<T> items, boolean hasMore) {
    public static <T> PageVO<T> slice(List<T> all, int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw CommunityException.invalid("页码至少为 1，每页最多 100 条");
        }
        int start = (int) Math.min((long) (page - 1) * size, all.size());
        int end = start + Math.min(size, all.size() - start);
        return new PageVO<>(all.subList(start, end), end < all.size());
    }
}
