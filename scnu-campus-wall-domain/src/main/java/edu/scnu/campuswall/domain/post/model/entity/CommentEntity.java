package edu.scnu.campuswall.domain.post.model.entity;

import java.time.Instant;
import java.util.List;

public record CommentEntity(long id, long postId, String authorId, Long parentId, String content,
                            List<String> images, Instant createdAt) {
    public CommentEntity {
        images = List.copyOf(images);
    }
}
