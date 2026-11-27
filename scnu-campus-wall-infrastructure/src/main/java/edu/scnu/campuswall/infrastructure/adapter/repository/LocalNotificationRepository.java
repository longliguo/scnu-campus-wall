package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

@Repository
@Profile("test-memory")
public class LocalNotificationRepository implements INotificationRepository {
    private final Map<String, List<NotificationEntity>> inboxes = new HashMap<>();
    private final java.util.Set<String> read = new java.util.HashSet<>();

    @Override
    public synchronized NotificationEntity add(String recipient, String actor, String type, String postId,
                                               String commentId, String content) {
        NotificationEntity notification =
                new NotificationEntity(java.util.UUID.randomUUID().toString(), recipient, actor, type, postId, commentId, content, Instant.now());
        inboxes.computeIfAbsent(recipient, key -> new ArrayList<>()).add(notification);
        return notification;
    }

    @Override
    public synchronized void removeLike(String recipient, String actor, String postId, String commentId) {
        List<NotificationEntity> inbox = inboxes.get(recipient);
        if (inbox != null) inbox.removeIf(item -> "like".equals(item.type())
                && postId.equals(item.postId()) && Objects.equals(item.commentId(), commentId) && item.actor().equals(actor));
    }

    @Override
    public synchronized PageVO<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly, int page, int size, PageCursor cursor) {
        Stream<NotificationEntity> items = inboxes.getOrDefault(recipient, List.of()).stream()
                .filter(event -> type.equals(event.type()))
                .filter(event -> !unreadOnly || !read.contains(event.id()));
        return PageVO.seek(items, cursor, page, size, event -> new PageCursor(0, 0, event.createdAt(), event.id()));
    }

    @Override
    public synchronized void markRead(String recipient, String type, String throughId) {
        List<NotificationEntity> inbox = inboxes.getOrDefault(recipient, List.of());
        NotificationEntity anchor =
                inbox.stream().filter(event -> event.id().equals(throughId) && event.type().equals(type))
                .findFirst().orElse(null);
        Comparator<NotificationEntity> order =
                java.util.Comparator.comparing(NotificationEntity::createdAt).thenComparing(NotificationEntity::id);
        for (NotificationEntity event : inbox) {
            if ((type == null || type.equals(event.type())) && (throughId == null || (anchor != null && order.compare(event, anchor) <= 0))) {
                read.add(event.id());
            }
        }
    }
}
