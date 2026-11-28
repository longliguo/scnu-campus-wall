package edu.scnu.campuswall.trigger.http.mapper;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import java.time.Instant;
import java.time.format.DateTimeParseException;

/** 兼容现有 HTTP 四段游标格式；领域和仓储只传递结构化排序位置。 */
public final class PageCursorHttpMapper {
    private PageCursorHttpMapper() {}

    public static PagePositionVO parse(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        if (value.length() > 128) {
            throw BusinessException.invalid("分页游标无效");
        }
        String[] fields = value.split("~", -1);
        if (fields.length != 4 || !fields[3].matches("[a-zA-Z0-9-]{1,36}")) {
            throw BusinessException.invalid("分页游标无效");
        }
        try {
            int pinned = Integer.parseInt(fields[0]);
            if (pinned != 0 && pinned != 1) {
                throw BusinessException.invalid("分页游标无效");
            }
            return new PagePositionVO(pinned, Long.parseLong(fields[1]), Instant.parse(fields[2]), fields[3]);
        } catch (NumberFormatException | DateTimeParseException error) {
            throw BusinessException.invalid("分页游标无效");
        }
    }

    public static String encode(PagePositionVO position) {
        if (position == null) return null;
        return position.priority() + "~" + position.rank() + "~" + position.time() + "~" + position.id();
    }

}
