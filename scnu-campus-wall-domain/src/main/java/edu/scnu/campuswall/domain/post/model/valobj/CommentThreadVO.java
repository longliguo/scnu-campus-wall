package edu.scnu.campuswall.domain.post.model.valobj;

import edu.scnu.campuswall.domain.post.model.entity.CommentEntity;

import java.util.List;
import edu.scnu.campuswall.types.paging.PagePositionVO;

public record CommentThreadVO(CommentEntity root, List<CommentEntity> replies, boolean repliesHasMore, PagePositionVO repliesNextCursor) {
    public static final int PREVIEW_SIZE = 3;

    public CommentThreadVO(CommentEntity root, List<CommentEntity> replies) {
        this(root, replies, false, null);
    }

    public CommentThreadVO {
        replies = List.copyOf(replies);
    }
}
