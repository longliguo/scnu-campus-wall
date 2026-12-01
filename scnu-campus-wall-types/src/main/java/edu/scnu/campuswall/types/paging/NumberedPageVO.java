package edu.scnu.campuswall.types.paging;

import java.util.List;

/** 不可变页码查询结果。 */
public record NumberedPageVO<T>(List<T> items, long total) {
    public NumberedPageVO { items = List.copyOf(items); }
}
