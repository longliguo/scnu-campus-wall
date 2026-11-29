package edu.scnu.campuswall.infrastructure.minio;

public interface MediaObjectStorage {
    void put(String bucket, String key, String contentType, byte[] bytes);

    byte[] get(String bucket, String key);
}
