package edu.scnu.campuswall.domain.post.adapter.port;

public interface IMediaStoragePort {
    void put(String bucket, String key, String contentType, byte[] bytes);

    byte[] get(String bucket, String key);
}
