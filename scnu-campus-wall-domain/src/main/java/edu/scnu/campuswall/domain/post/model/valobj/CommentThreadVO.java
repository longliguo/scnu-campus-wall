package edu.scnu.campuswall.domain.post.model.valobj;

import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;

import java.util.List;

public record CommentThreadVO(CommentEntity root, List<CommentEntity> replies) {
    public CommentThreadVO {
        replies = List.copyOf(replies);
    }
}
