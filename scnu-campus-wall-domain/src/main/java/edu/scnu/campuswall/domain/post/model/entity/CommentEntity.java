package edu.scnu.campuswall.domain.post.model.entity;

import java.time.Instant;
import java.util.List;

public record CommentEntity(String id, String postId, String authorId, String parentId, String replyToId, String content,
                            List<String> images, Instant createdAt) {
    public CommentEntity {
        images = List.copyOf(images);
    }
}
