package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.types.paging.Pagination;
import edu.scnu.campuswall.test.support.MemoryPagination;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

public class LocalNotificationRepository implements INotificationRepository {
    private final Map<String, List<NotificationEntity>> inboxes = new HashMap<>();
    private final java.util.Set<String> read = new java.util.HashSet<>();

    @Override
    public synchronized NotificationEntity add(String recipient, String actor, String type, String postId,
                                               String commentId, String content) {
        NotificationEntity notification =
                new NotificationEntity(java.util.UUID.randomUUID().toString(), recipient, actor, type, postId, commentId, content, Instant.now());
        inboxes.computeIfAbsent(recipient, (String key) -> new ArrayList<>()).add(notification);
        return notification;
    }

    @Override
    public synchronized void removeLike(String recipient, String actor, String postId, String commentId) {
        List<NotificationEntity> inbox = inboxes.get(recipient);
        if (inbox != null) inbox.removeIf((NotificationEntity item) -> "like".equals(item.type())
                && postId.equals(item.postId()) && Objects.equals(item.commentId(), commentId) && item.actor().equals(actor));
    }

    @Override
    public synchronized PageVO<NotificationEntity> findByRecipient(String recipient, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor) {
        Stream<NotificationEntity> items = inboxes.getOrDefault(recipient, List.of()).stream()
                .filter((NotificationEntity event) -> type.equals(event.type()))
                .filter((NotificationEntity event) -> !unreadOnly || !read.contains(event.id()));
        return MemoryPagination.seek(items, cursor, page, size, (NotificationEntity event) -> new PagePositionVO(0, 0, event.createdAt(), event.id()));
    }

    @Override
    public synchronized long countUnread(String recipient, String type) {
        return inboxes.getOrDefault(recipient, List.of()).stream()
                .filter((NotificationEntity event) -> type.equals(event.type()) && !read.contains(event.id())).count();
    }

    @Override
    public synchronized void markRead(String recipient, String type, String throughId) {
        List<NotificationEntity> inbox = inboxes.getOrDefault(recipient, List.of());
        NotificationEntity anchor =
                inbox.stream().filter((NotificationEntity event) -> event.id().equals(throughId) && event.type().equals(type))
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
