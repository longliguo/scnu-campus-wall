package edu.scnu.campuswall.domain.notification.adapter.repository;

import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import java.util.List;

public interface INotificationRepository {
    NotificationEntity add(String recipient, String actor, String type, long postId, Long commentId, String content);
    void removeLike(String recipient, String actor, long postId, Long commentId);
    List<NotificationEntity> findByRecipient(String recipient);
}
