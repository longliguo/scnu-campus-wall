package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Repository
@Profile("test-memory")
public class LocalMediaRepository implements IMediaRepository {
    private final Map<String, MediaReference> staged = new HashMap<>();
    private final Map<String, MediaReference> ready = new HashMap<>();

    @Override
    public synchronized MediaReference stage(String id, String owner, String type, int size) {
        IMediaRepository.MediaReference reference = new MediaReference(id, owner, type, "", id);
        staged.put(id, reference);
        return reference;
    }

    @Override
    public synchronized void markReady(String recordId) {
        ready.put(recordId, staged.remove(recordId));
    }

    @Override
    public synchronized void markFailed(String recordId) {
        staged.remove(recordId);
    }

    @Override
    public synchronized Optional<MediaReference> find(String id) {
        return Optional.ofNullable(ready.get(id));
    }
}
