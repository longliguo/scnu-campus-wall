package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.post.adapter.port.IMediaStoragePort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
@Profile("test-memory")
public class LocalMediaStoragePort implements IMediaStoragePort {
    private final Map<String, byte[]> images = new HashMap<>();
    private long totalBytes;

    @Override
    public synchronized void put(String bucket, String key, String contentType, byte[] bytes) {
        if (totalBytes + bytes.length > 50L * 1024 * 1024) {
            throw CommunityException.invalid("本地图片空间已满，重启联调服务后可继续");
        }
        images.put(key, bytes);
        totalBytes += bytes.length;
    }

    @Override
    public synchronized byte[] get(String bucket, String key) {
        return images.get(key);
    }
}
