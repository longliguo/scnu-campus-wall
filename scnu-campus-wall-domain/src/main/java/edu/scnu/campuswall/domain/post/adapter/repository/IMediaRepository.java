package edu.scnu.campuswall.domain.post.adapter.repository;

import java.util.Optional;

public interface IMediaRepository {
    record MediaReference(String recordId, String owner, String type, String bucket, String key) {}

    MediaReference stage(String id, String owner, String type, int size);

    void markReady(String recordId);

    void markFailed(String recordId);

    Optional<MediaReference> find(String id);

    default Optional<String> findOwner(String id) {
        return find(id).map(MediaReference::owner);
    }
}
