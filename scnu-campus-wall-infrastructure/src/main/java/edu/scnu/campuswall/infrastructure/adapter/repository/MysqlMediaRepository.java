package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

@Repository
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
        mediaDao.insertMedia(recordId, id, db.userId(owner), bucket, key.getBytes(StandardCharsets.UTF_8), type, size);
        return new MediaReference(recordId, owner, type, bucket, key);
    }

    @Override
    public void markReady(String recordId) {
        mediaDao.updateMediaStatus(recordId, "ready");
    }

    @Override
    public void markFailed(String recordId) {
        mediaDao.updateMediaStatus(recordId, "failed");
    }

    @Override
    public Optional<MediaReference> find(String id) {
        return Optional.ofNullable(mediaDao.getReadyMediaByCode(id)).map((MediaPO row) -> new MediaReference(row.getId(),
                row.getUserCode(), row.getContentType(), row.getBucketName(),
                new String(row.getObjectKey(), StandardCharsets.UTF_8)));
    }

    @Override
    public Optional<String> findOwner(String id) {
        return Optional.ofNullable(mediaDao.getReadyMediaOwnerByCode(id));
    }
}
