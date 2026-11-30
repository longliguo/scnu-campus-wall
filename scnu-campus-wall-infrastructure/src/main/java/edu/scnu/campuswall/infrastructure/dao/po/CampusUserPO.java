package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** campus_user 表的完整持久化映射。 */
@Getter
@Setter
public class CampusUserPO {
    private String id;
    private String userCode;
    private String nickname;
    private String avatarMediaId;
    private String verificationStatus;
    private String campusRole;
    private Boolean deleted;
    private Boolean banned;
    private Instant createTime;
    private Instant updateTime;
}
