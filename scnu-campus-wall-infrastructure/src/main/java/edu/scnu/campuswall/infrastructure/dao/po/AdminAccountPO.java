package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** admin_account 表的完整持久化映射。 */
@Getter
@Setter
public class AdminAccountPO {
    private String id;
    private String username;
    private String passwordHash;
    private Instant createTime;
    private Instant updateTime;
}
