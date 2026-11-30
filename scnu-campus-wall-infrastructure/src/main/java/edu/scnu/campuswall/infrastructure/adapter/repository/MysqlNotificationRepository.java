package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import edu.scnu.campuswall.infrastructure.dao.INotificationDao;
import edu.scnu.campuswall.infrastructure.dao.po.CampusUserPO;
import java.util.Map;
import java.util.HashMap;
import edu.scnu.campuswall.infrastructure.dao.po.NotificationPO;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;


@Repository
public class MysqlNotificationRepository implements INotificationRepository {
    private final IProfileDao userIds;
    private final INotificationDao notifications;

    public MysqlNotificationRepository(IProfileDao userIds, INotificationDao notifications) {
        this.userIds = userIds;
        this.notifications = notifications;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public NotificationEntity add(String recipient, String actor, String type, String postId,
                                  String commentId, String content) {
        String id = java.util.UUID.randomUUID().toString();
        NotificationPO row = new NotificationPO();
        row.setId(id);
        row.setRecipientId(java.util.Objects.requireNonNull(userIds.getUserIdByCode(recipient)));
        row.setActorId(java.util.Objects.requireNonNull(userIds.getUserIdByCode(actor)));
        row.setEventType(type);
        row.setPostId(postId);
        row.setCommentId(commentId);
        row.setPreview(content);
        notifications.insertNotification(row);
        return new NotificationEntity(id, recipient, actor, type, postId, commentId, content, Instant.now());
    }

    @Override
    public void removeLike(String recipient, String actor, String postId, String commentId) {
        notifications.deleteLikeNotification(java.util.Objects.requireNonNull(userIds.getUserIdByCode(recipient)), java.util.Objects.requireNonNull(userIds.getUserIdByCode(actor)), postId, commentId);
    }

    @Override
    public PageVO<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor) {
        long offset = Pagination.offset(page, size);
        List<NotificationPO> rows =
                notifications.listNotifications(java.util.Objects.requireNonNull(userIds.getUserIdByCode(recipient)), type, unreadOnly, size + 1, offset, cursor);
        List<NotificationPO> selected = rows.subList(0, Math.min(size, rows.size()));
        Map<String, String> actors = new HashMap<String, String>();
        if (!selected.isEmpty()) {
            for (CampusUserPO actor : userIds.listUsersByIds(selected.stream().map(NotificationPO::getActorId).distinct().toList())) {
                actors.put(actor.getId(), actor.getUserCode());
            }
        }
        List<NotificationEntity> items = selected.stream().map((NotificationPO row) ->
                new NotificationEntity(row.getId(), recipient, actors.get(row.getActorId()),
                        row.getEventType(), row.getPostId(), row.getCommentId(),
                        row.getPreview(), row.getCreateTime())).toList();
        boolean more = rows.size() > size;
        NotificationEntity last = items.isEmpty() ? null : items.get(items.size() - 1);
        return new PageVO<>(items, more, more ? new PagePositionVO(0, 0,
                last.createdAt(), last.id()) : null);
    }

    @Override
    public long countUnread(String recipient, String type) {
        return notifications.countUnreadNotifications(java.util.Objects.requireNonNull(userIds.getUserIdByCode(recipient)), type);
    }

    @Override
    public void markRead(String recipient, String type, String throughId) {
        String userId = java.util.Objects.requireNonNull(userIds.getUserIdByCode(recipient));
        if (throughId == null) {
            notifications.updateReadTimeByRecipient(userId);
            return;
        }
        notifications.updateReadTimeThroughNotification(userId, type, throughId);
    }
}
