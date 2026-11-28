package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;

/** 帖子与媒体标识关联。 */
@Getter
@Setter
public class PostMediaPO {
    private String postId;
    private String mediaCode;
}
