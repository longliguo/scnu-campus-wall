package edu.scnu.campuswall.trigger.http.mapper;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PageCursorHttpMapperTest {
    @Test
    void preservesExistingFourFieldCursorIncludingMicroseconds() {
        String cursor = "1~42~2026-11-28T00:00:00.123456Z~post-id";
        PagePositionVO position = PageCursorHttpMapper.parse(cursor);
        assertEquals(1, position.priority());
        assertEquals(42, position.rank());
        assertEquals(Instant.parse("2026-11-28T00:00:00.123456Z"), position.time());
        assertEquals("post-id", position.id());
        assertEquals(cursor, PageCursorHttpMapper.encode(position));
        assertNull(PageCursorHttpMapper.parse(null));
        assertNull(PageCursorHttpMapper.parse(""));
        assertNull(PageCursorHttpMapper.encode(null));
    }

    @Test
    void rejectsMalformedCursorAsInvalidBusinessInput() {
        for (String cursor : List.of("broken", "2~0~2026-11-28T00:00:00Z~p", "x~0~2026-11-28T00:00:00Z~p",
                "0~x~2026-11-28T00:00:00Z~p", "0~0~bad-time~p", "0~0~2026-11-28T00:00:00Z~p/1",
                "0~0~2026-11-28T00:00:00Z~", "x".repeat(129))) {
            BusinessException error = assertThrows(BusinessException.class, () -> PageCursorHttpMapper.parse(cursor));
            assertEquals(BusinessException.Kind.INVALID, error.kind());
        }
    }
}
