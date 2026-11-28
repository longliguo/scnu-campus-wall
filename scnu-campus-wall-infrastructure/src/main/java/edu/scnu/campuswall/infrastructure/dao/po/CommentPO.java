package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 评论读取结果，热度仅由热度分页查询返回。 */
@Getter
@Setter
public class CommentPO {
    private String id;
    private String postId;
    private String rootCommentId;
    private String replyToCommentId;
    private String content;
    private Instant createTime;
    private String userCode;
    private String mediaCode;
    private Long heat;
}
