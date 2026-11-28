package edu.scnu.campuswall.types.paging;

import java.time.Instant;
import java.util.Comparator;

/** 通用降序排序位置；业务方决定优先级和排名值，不包含协议编解码。 */
public record PagePositionVO(int priority, long rank, Instant time, String id) implements Comparable<PagePositionVO> {
    private static final Comparator<PagePositionVO> ORDER = Comparator.comparingInt(PagePositionVO::priority)
            .thenComparingLong(PagePositionVO::rank).thenComparing(PagePositionVO::time).thenComparing(PagePositionVO::id);

    @Override
    public int compareTo(PagePositionVO other) {
        return ORDER.compare(this, other);
    }
}
