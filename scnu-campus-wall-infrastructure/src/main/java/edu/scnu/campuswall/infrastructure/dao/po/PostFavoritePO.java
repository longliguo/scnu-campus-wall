package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** post_favorite 表的完整持久化映射。 */
@Getter
@Setter
public class PostFavoritePO {
    private String id;
    private String userId;
    private String postId;
    private Instant createTime;
    private Instant updateTime;
}
