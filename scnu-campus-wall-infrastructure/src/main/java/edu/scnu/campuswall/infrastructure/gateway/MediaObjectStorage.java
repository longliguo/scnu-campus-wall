package edu.scnu.campuswall.infrastructure.gateway;

public interface MediaObjectStorage {
    void put(String bucket, String key, String contentType, byte[] bytes);

    byte[] get(String bucket, String key);
}
