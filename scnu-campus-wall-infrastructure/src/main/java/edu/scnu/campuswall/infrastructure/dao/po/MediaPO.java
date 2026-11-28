package edu.scnu.campuswall.infrastructure.dao.po;

import lombok.Getter;
import lombok.Setter;

/** 可用媒体对象及其存储元数据。 */
@Getter
@Setter
public class MediaPO {
    private String id;
    private String userCode;
    private String contentType;
    private String bucketName;
    private byte[] objectKey;
}
