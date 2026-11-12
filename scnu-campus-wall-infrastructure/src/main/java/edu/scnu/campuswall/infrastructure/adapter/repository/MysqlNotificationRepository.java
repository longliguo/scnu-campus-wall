package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusJdbc;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
@Profile("local")
public class MysqlNotificationRepository implements INotificationRepository {
    private final CampusJdbc db;

    public MysqlNotificationRepository(CampusJdbc db) {
        this.db = db;
    }

    @Override
    public NotificationEntity add(String recipient, String actor, String type, String postId,
                                  String commentId, String content) {
        String id = db.insert("""
                INSERT INTO notification (id, recipient_id, actor_id, event_type, post_id, comment_id, preview)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, db.userId(recipient), db.userId(actor), type, postId, commentId, content);
        return new NotificationEntity(id, recipient, actor, type, postId, commentId, content, Instant.now());
    }

    @Override
    public void removeLike(String recipient, String actor, String postId, String commentId) {
        db.sql("""
                DELETE FROM notification
                WHERE recipient_id = ? AND event_type = 'like' AND actor_id = ? AND post_id = ? AND comment_id <=> ?
                """, db.userId(recipient), db.userId(actor), postId, commentId).update();
    }

    @Override
    public List<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly) {
        return db.sql("""
                SELECT n.*, u.user_code FROM notification n JOIN campus_user u ON u.id = n.actor_id
                WHERE n.recipient_id = ? AND n.event_type = ? AND (? = FALSE OR n.read_time IS NULL)
                """, db.userId(recipient), type, unreadOnly).query((rs, row) ->
                new NotificationEntity(rs.getString("id"), recipient, rs.getString("user_code"),
                        rs.getString("event_type"), rs.getString("post_id"), rs.getString("comment_id"),
                        rs.getString("preview"), rs.getTimestamp("create_time").toInstant())).list();
    }

    @Override
    public void markRead(String recipient, String type, String throughId) {
        String userId = db.userId(recipient);
        if (throughId == null) {
            db.sql("UPDATE notification SET read_time = UTC_TIMESTAMP(6) WHERE recipient_id = ? AND read_time IS NULL",
                    userId).update();
            return;
        }
        db.sql("""
                UPDATE notification n JOIN notification anchor
                  ON anchor.id = ? AND anchor.recipient_id = n.recipient_id AND anchor.event_type = n.event_type
                SET n.read_time = UTC_TIMESTAMP(6)
                WHERE n.recipient_id = ? AND n.event_type = ? AND n.read_time IS NULL
                  AND (n.create_time, n.id) <= (anchor.create_time, anchor.id)
                """, throughId, userId, type).update();
    }
}
