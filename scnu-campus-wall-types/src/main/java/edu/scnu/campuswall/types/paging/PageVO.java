package edu.scnu.campuswall.types.paging;

import java.util.List;

/** 不可变分页结果；下一页位置在入口适配器中转换为协议游标。 */
public record PageVO<T>(List<T> items, boolean hasMore, PagePositionVO nextCursor) {
    public PageVO {
        items = List.copyOf(items);
    }

    public PageVO(List<T> items, boolean hasMore) {
        this(items, hasMore, null);
    }
}
