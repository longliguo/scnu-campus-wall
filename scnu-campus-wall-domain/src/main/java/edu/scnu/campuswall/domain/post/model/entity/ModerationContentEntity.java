package edu.scnu.campuswall.domain.post.model.entity;

import java.time.Instant;
import java.util.List;

/** 管理内容列表；帖子和评论均携带原帖标识，图片按本页批量组装。 */
public record ModerationContentEntity(String id, String postId, String authorId, String content,
                                      List<String> images, Instant createdAt) {
    public ModerationContentEntity { images = List.copyOf(images); }
}
