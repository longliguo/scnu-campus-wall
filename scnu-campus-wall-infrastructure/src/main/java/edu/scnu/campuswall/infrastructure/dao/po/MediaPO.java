package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** media_object 表的完整持久化映射。 */
@Getter
@Setter
public class MediaPO {
    private String id;
    private String mediaCode;
    private String ownerId;
    private String bucketName;
    private byte[] objectKey;
    private String contentType;
    private Long byteSize;
    private String status;
    private Instant createTime;
    private Instant updateTime;
}
