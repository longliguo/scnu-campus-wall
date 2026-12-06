package edu.scnu.campuswall.infrastructure.dao.po;

import java.time.Instant;
import lombok.Data;

@Data
public class SystemConfigPO {
    private Long id;
    private String configKey;
    private String configValue;
    private String description;
    private Instant createTime;
    private Instant updateTime;
}
