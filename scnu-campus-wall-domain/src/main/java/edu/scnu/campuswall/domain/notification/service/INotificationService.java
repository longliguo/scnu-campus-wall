package edu.scnu.campuswall.domain.notification.service;

import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;

/** Notification 领域能力契约。 */
public interface INotificationService {
    void like(String recipient, String actor, String postId, String commentId, String content, boolean active);
    void comment(String recipient, String actor, String postId, String commentId, String content);
    PageVO<NotificationEntity> list(String user, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor);
    long unreadCount(String user, String type);
    void markRead(String user, String type, String throughId);
}
