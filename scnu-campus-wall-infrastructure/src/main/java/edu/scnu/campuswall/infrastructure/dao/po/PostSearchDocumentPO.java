package edu.scnu.campuswall.infrastructure.dao.po;

import java.time.Instant;

/** 搜索投影所需的帖子字段。 */
public record PostSearchDocumentPO(String id, String content, String category, Boolean pinned,
                                   Long pinOrder, Instant createdAt, Boolean removed, String authorId) {
}
