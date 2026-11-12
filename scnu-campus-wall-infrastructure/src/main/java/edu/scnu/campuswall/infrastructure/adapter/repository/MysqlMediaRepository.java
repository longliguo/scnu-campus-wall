package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.post.adapter.repository.IMediaRepository;
import edu.scnu.campuswall.domain.post.model.entity.MediaEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusJdbc;
import edu.scnu.campuswall.infrastructure.gateway.MediaObjectStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Repository
@Profile("local")
public class MysqlMediaRepository implements IMediaRepository {
    private record ObjectRef(String owner, String type, String bucket, String key) {}

    private final CampusJdbc db;
    private final MediaObjectStorage storage;
    private final String bucket;

    public MysqlMediaRepository(CampusJdbc db, MediaObjectStorage storage, @Value("${campus.minio.bucket}") String bucket) {
        this.db = db;
        this.storage = storage;
        this.bucket = bucket;
    }

    @Override
    public void save(MediaEntity media) {
        String key = "images/" + media.id();
        String id = db.insert("""
                INSERT INTO media_object (id, media_code, owner_id, bucket_name, object_key, content_type, byte_size)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, media.id(), db.userId(media.owner()), bucket, key.getBytes(StandardCharsets.UTF_8),
                media.type(), media.bytes().length);
        try {
            storage.put(bucket, key, media.type(), media.bytes());
            db.sql("UPDATE media_object SET status = 'ready' WHERE id = ?", id).update();
        } catch (RuntimeException error) {
            try {
                db.sql("UPDATE media_object SET status = 'failed' WHERE id = ?", id).update();
            } catch (RuntimeException updateError) {
                error.addSuppressed(updateError);
            }
            throw error;
        }
    }

    @Override
    public Optional<MediaEntity> find(String id) {
        return db.sql("""
                SELECT u.user_code, m.content_type, m.bucket_name, m.object_key
                FROM media_object m JOIN campus_user u ON u.id = m.owner_id
                WHERE m.media_code = ? AND m.status = 'ready'
                """, id).query((rs, row) -> new ObjectRef(rs.getString("user_code"),
                rs.getString("content_type"), rs.getString("bucket_name"),
                new String(rs.getBytes("object_key"), StandardCharsets.UTF_8))).optional()
                .map(ref -> new MediaEntity(id, ref.owner(), ref.type(), storage.get(ref.bucket(), ref.key())));
    }

    @Override
    public Optional<String> findOwner(String id) {
        return db.sql("""
                SELECT u.user_code FROM media_object m JOIN campus_user u ON u.id = m.owner_id
                WHERE m.media_code = ? AND m.status = 'ready'
                """, id).query(String.class).optional();
    }
}
