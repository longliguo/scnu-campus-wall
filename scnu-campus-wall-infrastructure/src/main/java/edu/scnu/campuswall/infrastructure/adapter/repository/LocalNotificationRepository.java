package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Repository
@Profile("local")
public class LocalNotificationRepository implements INotificationRepository {
    private final Map<String, List<NotificationEntity>> inboxes = new HashMap<>();
    private long id;

    @Override
    public synchronized NotificationEntity add(String recipient, String actor, String type, long postId,
                                               Long commentId, String content) {
        var notification = new NotificationEntity(++id, recipient, actor, type, postId, commentId, content, Instant.now());
        inboxes.computeIfAbsent(recipient, key -> new ArrayList<>()).add(notification);
        return notification;
    }

    @Override
    public synchronized void removeLike(String recipient, String actor, long postId, Long commentId) {
        var inbox = inboxes.get(recipient);
        if (inbox != null) inbox.removeIf(item -> "like".equals(item.type())
                && item.postId() == postId && Objects.equals(item.commentId(), commentId) && item.actor().equals(actor));
    }

    @Override
    public synchronized List<NotificationEntity> findByRecipient(String recipient) {
        return List.copyOf(inboxes.getOrDefault(recipient, List.of()));
    }
}
