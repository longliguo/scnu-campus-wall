package edu.scnu.campuswall.domain.post.adapter.repository;

import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import java.util.Optional;

public interface IMediaRepository {
    void save(MediaEntity media);
    Optional<MediaEntity> find(String id);

    default Optional<String> findOwner(String id) {
        return find(id).map(MediaEntity::owner);
    }
}
