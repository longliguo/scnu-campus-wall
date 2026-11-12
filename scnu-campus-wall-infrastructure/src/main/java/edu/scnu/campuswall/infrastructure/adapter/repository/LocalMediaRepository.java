package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Repository
@Profile("test-memory")
public class LocalMediaRepository implements IMediaRepository {
    private final Map<String, MediaEntity> images = new HashMap<>();
    private long totalBytes;

    @Override
    public synchronized void save(MediaEntity media) {
        if (totalBytes + media.bytes().length > 50L * 1024 * 1024) {
            throw CommunityException.invalid("本地图片空间已满，重启联调服务后可继续");
        }
        images.put(media.id(), media);
        totalBytes += media.bytes().length;
    }

    @Override
    public synchronized Optional<MediaEntity> find(String id) {
        return Optional.ofNullable(images.get(id));
    }
}
