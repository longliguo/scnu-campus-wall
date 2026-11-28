package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;

/** 帖子的互动计数及当前用户状态，单条查询不返回 id。 */
@Getter
@Setter
public class PostInteractionPO {
    private String id;
    private Long likes;
    private Long comments;
    private Boolean liked;
    private Boolean favorited;
}
