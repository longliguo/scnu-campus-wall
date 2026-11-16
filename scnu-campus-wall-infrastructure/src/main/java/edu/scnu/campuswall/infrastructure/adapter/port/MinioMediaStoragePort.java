package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.domain.post.adapter.port.IMediaStoragePort;
import edu.scnu.campuswall.infrastructure.gateway.MediaObjectStorage;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class MinioMediaStoragePort implements IMediaStoragePort {
    private final MediaObjectStorage storage;

    public MinioMediaStoragePort(MediaObjectStorage storage) {
        this.storage = storage;
    }

    @Override
    public void put(String bucket, String key, String contentType, byte[] bytes) {
        storage.put(bucket, key, contentType, bytes);
    }

    @Override
    public byte[] get(String bucket, String key) {
        return storage.get(bucket, key);
    }
}
