package edu.scnu.campuswall.domain.notification.adapter.repository;

import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import java.util.List;

public interface INotificationRepository {
    NotificationEntity add(String recipient, String actor, String type, String postId, String commentId, String content);
    void removeLike(String recipient, String actor, String postId, String commentId);
    List<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly);
    void markRead(String recipient, String type, String throughId);
}
