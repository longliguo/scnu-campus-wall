package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.IMediaDao;
import org.springframework.beans.factory.annotation.Value;
import edu.scnu.campuswall.infrastructure.dao.po.MediaPO;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

@Repository
public class MysqlMediaRepository implements IMediaRepository {
    private static final DateTimeFormatter IMAGE_DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final ZoneId IMAGE_ZONE = ZoneId.of("Asia/Shanghai");
    private final IProfileDao userIds;
    private final IMediaDao mediaDao;
    private final String bucket;

    public MysqlMediaRepository(IProfileDao userIds, IMediaDao mediaDao, @Value("${campus.minio.bucket}") String bucket) {
        this.userIds = userIds;
        this.mediaDao = mediaDao;
        this.bucket = bucket;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public MediaReference stage(String id, String owner, String type, int size) {
        String key = "images/" + IMAGE_DATE.format(LocalDate.now(IMAGE_ZONE)) + "/" + id;
        String recordId = UUID.randomUUID().toString();
        MediaPO row = new MediaPO();
        row.setId(recordId);
        row.setMediaCode(id);
        row.setOwnerId(java.util.Objects.requireNonNull(userIds.getUserIdByCode(owner)));
        row.setBucketName(bucket);
        row.setObjectKey(key.getBytes(StandardCharsets.UTF_8));
        row.setContentType(type);
        row.setByteSize((long) size);
        mediaDao.insertMedia(row);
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
        return Optional.ofNullable(mediaDao.getReadyMediaByCode(id)).flatMap((MediaPO row) ->
                Optional.ofNullable(userIds.getUserCodeById(row.getOwnerId())).map((String owner) ->
                        new MediaReference(row.getId(), owner, row.getContentType(), row.getBucketName(),
                                new String(row.getObjectKey(), StandardCharsets.UTF_8))));
    }

    @Override
    public Optional<String> findOwner(String id) {
        return Optional.ofNullable(mediaDao.getReadyMediaOwnerByCode(id));
    }
}
