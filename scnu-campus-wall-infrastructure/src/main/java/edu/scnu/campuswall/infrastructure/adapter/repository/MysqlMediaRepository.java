package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

@Repository
@Profile("local")
public class MysqlMediaRepository implements IMediaRepository {
    private final CampusIds db;
    private final IMediaDao mediaDao;
    private final String bucket;

    public MysqlMediaRepository(CampusIds db, IMediaDao mediaDao, @Value("${campus.minio.bucket}") String bucket) {
        this.db = db;
        this.mediaDao = mediaDao;
        this.bucket = bucket;
    }

    @Override
    public MediaReference stage(String id, String owner, String type, int size) {
        String key = "images/" + id;
        String recordId = UUID.randomUUID().toString();
        mediaDao.insert(recordId, id, db.userId(owner), bucket, key.getBytes(StandardCharsets.UTF_8), type, size);
        return new MediaReference(recordId, owner, type, bucket, key);
    }

    @Override
    public void markReady(String recordId) {
        mediaDao.updateStatus(recordId, "ready");
    }

    @Override
    public void markFailed(String recordId) {
        mediaDao.updateStatus(recordId, "failed");
    }

    @Override
    public Optional<MediaReference> find(String id) {
        return Optional.ofNullable(mediaDao.find(id)).map(row -> new MediaReference((String) row.get("id"),
                (String) row.get("user_code"), (String) row.get("content_type"), (String) row.get("bucket_name"),
                new String((byte[]) row.get("object_key"), StandardCharsets.UTF_8)));
    }

    @Override
    public Optional<String> findOwner(String id) {
        return Optional.ofNullable(mediaDao.findOwner(id));
    }
}
