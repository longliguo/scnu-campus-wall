package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.infrastructure.dao.CampusIds;
import edu.scnu.campuswall.infrastructure.dao.INotificationDao;
import edu.scnu.campuswall.infrastructure.dao.po.NotificationPO;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;


@Repository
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
        notifications.insertNotification(id, db.userId(recipient), db.userId(actor), type, postId, commentId, content);
        return new NotificationEntity(id, recipient, actor, type, postId, commentId, content, Instant.now());
    }

    @Override
    public void removeLike(String recipient, String actor, String postId, String commentId) {
        notifications.deleteLikeNotification(db.userId(recipient), db.userId(actor), postId, commentId);
    }

    @Override
    public PageVO<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor) {
        long offset = Pagination.offset(page, size);
        List<NotificationPO> rows =
                notifications.listNotifications(db.userId(recipient), type, unreadOnly, size + 1, offset, cursor);
        List<NotificationEntity> items = rows.stream().limit(size).map((NotificationPO row) ->
                new NotificationEntity(row.getId(), recipient, row.getUserCode(),
                        row.getEventType(), row.getPostId(), row.getCommentId(),
                        row.getPreview(), row.getCreateTime())).toList();
        boolean more = rows.size() > size;
        NotificationEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0,
                last.createdAt(), last.id()) : null);
    }

    @Override
    public void markRead(String recipient, String type, String throughId) {
        String userId = db.userId(recipient);
        if (throughId == null) {
            notifications.updateReadTimeByRecipient(userId);
            return;
        }
        notifications.updateReadTimeThroughNotification(userId, type, throughId);
    }
}
