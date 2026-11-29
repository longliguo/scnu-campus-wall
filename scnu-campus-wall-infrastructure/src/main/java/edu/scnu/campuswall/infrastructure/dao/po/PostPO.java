package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** post 表的完整持久化映射。 */
@Getter
@Setter
public class PostPO {
    private String id;
    private String authorId;
    private String categoryId;
    private String content;
    private String contactType;
    private String contactAccount;
    private Boolean pinned;
    private Long pinOrder;
    private Instant removeTime;
    private Long viewCount;
    private Instant createTime;
    private Instant updateTime;
}
