package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** post_category 表的完整持久化映射。 */
@Getter
@Setter
public class PostCategoryPO {
    private String id;
    private String code;
    private String label;
    private Integer sortOrder;
    private Boolean publishable;
    private Boolean enabled;
    private Boolean deleted;
    private Instant createTime;
    private Instant updateTime;
}
