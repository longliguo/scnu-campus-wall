package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.INotificationDao;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Map;


@Repository
@Profile("local")
public class MysqlNotificationRepository implements INotificationRepository {
    private final CampusIds db;
    private final INotificationDao notifications;

    public MysqlNotificationRepository(CampusIds db, INotificationDao notifications) {
        this.db = db;
        this.notifications = notifications;
    }

    @Override
    public NotificationEntity add(String recipient, String actor, String type, String postId,
                                  String commentId, String content) {
        String id = java.util.UUID.randomUUID().toString();
        notifications.insert(id, db.userId(recipient), db.userId(actor), type, postId, commentId, content);
        return new NotificationEntity(id, recipient, actor, type, postId, commentId, content, Instant.now());
    }

    @Override
    public void removeLike(String recipient, String actor, String postId, String commentId) {
        notifications.removeLike(db.userId(recipient), db.userId(actor), postId, commentId);
    }

    @Override
    public PageVO<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly, int page, int size, PageCursor cursor) {
        long offset = PageVO.offset(page, size);
        List<Map<String, Object>> rows =
                notifications.find(db.userId(recipient), type, unreadOnly, size + 1, offset, cursor);
        List<NotificationEntity> items = rows.stream().limit(size).map(row ->
                new NotificationEntity((String) row.get("id"), recipient, (String) row.get("user_code"),
                        (String) row.get("event_type"), (String) row.get("post_id"), (String) row.get("comment_id"),
                        (String) row.get("preview"), ((java.sql.Timestamp) row.get("create_time")).toInstant())).toList();
        boolean more = rows.size() > size;
        NotificationEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PageCursor(0, 0,
                last.createdAt(), last.id()).encode() : null);
    }

    @Override
    public void markRead(String recipient, String type, String throughId) {
        String userId = db.userId(recipient);
        if (throughId == null) {
            notifications.markAllRead(userId);
            return;
        }
        notifications.markThrough(userId, type, throughId);
    }
}
