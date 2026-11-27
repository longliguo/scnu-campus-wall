package edu.scnu.campuswall.domain.post.model.entity;

import java.time.Instant;

/** 当前帖子参与搜索、筛选和排序的数据。 */
public record PostSearchDocumentEntity(String id, String content, String category, Boolean pinned,
                                       Long pinOrder, Instant createdAt, Boolean removed, String authorId) {
}
