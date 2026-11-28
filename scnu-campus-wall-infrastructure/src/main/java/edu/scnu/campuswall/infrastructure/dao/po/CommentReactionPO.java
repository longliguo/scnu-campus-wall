package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;

/** 评论点赞计数及当前用户状态。 */
@Getter
@Setter
public class CommentReactionPO {
    private Long likes;
    private Boolean liked;
}
