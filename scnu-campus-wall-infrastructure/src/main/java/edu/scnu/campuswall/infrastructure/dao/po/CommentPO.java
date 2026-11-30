package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** post_comment 表的完整持久化映射。 */
@Getter
@Setter
public class CommentPO {
    private String id;
    private String postId;
    private String authorId;
    private String rootCommentId;
    private String replyToCommentId;
    private String content;
    private String mediaId;
    private Boolean deleted;
    private Instant createTime;
    private Instant updateTime;
}
