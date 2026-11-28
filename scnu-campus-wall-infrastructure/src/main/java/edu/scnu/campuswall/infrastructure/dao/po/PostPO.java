package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 帖子及收藏分页投影。 */
@Getter
@Setter
public class PostPO {
    private String id;
    private String content;
    private String contactType;
    private String contactAccount;
    private Boolean pinned;
    private Long pinOrder;
    private Instant createTime;
    private Long viewCount;
    private Instant removeTime;
    private String userCode;
    private String code;
    private Instant favoriteTime;
    private String favoriteId;
}
