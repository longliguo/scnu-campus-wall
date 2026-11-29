package edu.scnu.campuswall.domain.notification.adapter.repository;

import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;

public interface INotificationRepository {
    NotificationEntity add(String recipient, String actor, String type, String postId, String commentId, String content);

    void removeLike(String recipient, String actor, String postId, String commentId);

    PageVO<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor);

    long countUnread(String recipient, String type);

    void markRead(String recipient, String type, String throughId);
}
