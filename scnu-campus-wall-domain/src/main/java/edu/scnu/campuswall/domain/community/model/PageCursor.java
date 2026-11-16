package edu.scnu.campuswall.domain.community.model;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Comparator;

public record PageCursor(int pinned, long rank, Instant time, String id) implements Comparable<PageCursor> {
    private static final Comparator<PageCursor> ORDER = Comparator.comparingInt(PageCursor::pinned)
            .thenComparingLong(PageCursor::rank).thenComparing(PageCursor::time).thenComparing(PageCursor::id);

    public static PageCursor parse(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        if (value.length() > 128) {
            throw CommunityException.invalid("分页游标无效");
        }
        String[] fields = value.split("~", -1);
        if (fields.length != 4 || !fields[3].matches("[a-zA-Z0-9-]{1,36}")) {
            throw CommunityException.invalid("分页游标无效");
        }
        try {
            int pinned = Integer.parseInt(fields[0]);
            if (pinned != 0 && pinned != 1) {
                throw CommunityException.invalid("分页游标无效");
            }
            return new PageCursor(pinned, Long.parseLong(fields[1]), Instant.parse(fields[2]), fields[3]);
        } catch (NumberFormatException | DateTimeParseException error) {
            throw CommunityException.invalid("分页游标无效");
        }
    }

    public String encode() {
        return pinned + "~" + rank + "~" + time + "~" + id;
    }

    @Override
    public int compareTo(PageCursor other) {
        return ORDER.compare(this, other);
    }
}
