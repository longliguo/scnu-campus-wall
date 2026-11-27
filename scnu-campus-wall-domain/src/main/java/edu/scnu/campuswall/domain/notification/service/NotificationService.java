package edu.scnu.campuswall.domain.notification.service;

import edu.scnu.campuswall.domain.community.model.CommunityException;
import edu.scnu.campuswall.domain.community.model.PageCursor;
import edu.scnu.campuswall.domain.community.model.PageVO;
import edu.scnu.campuswall.domain.notification.adapter.port.INotificationPort;
import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile({"local", "test-memory"})
public class NotificationService {
    private final INotificationRepository notifications;
    private final INotificationPort port;

    public NotificationService(INotificationRepository notifications, INotificationPort port) {
        this.notifications = notifications;
        this.port = port;
    }

    public void like(String recipient, String actor, String postId, String commentId, String content, boolean active) {
        if (!active) {
            notifications.removeLike(recipient, actor, postId, commentId);
        } else {
            add(recipient, actor, "like", postId, commentId, content);
        }
    }

    public void comment(String recipient, String actor, String postId, String commentId, String content) {
        add(recipient, actor, "comment", postId, commentId, content);
    }

    public PageVO<NotificationEntity> list(String user, String type, boolean unreadOnly, int page, int size, PageCursor cursor) {
        if (!"like".equals(type) && !"comment".equals(type)) {
            throw CommunityException.invalid("请选择有效的通知类别");
        }
        return notifications.findByRecipient(user, type, unreadOnly, page, size, cursor);
    }

    public void markRead(String user, String type, String throughId) {
        boolean missingPair = (type == null) != (throughId == null);
        boolean invalidType = type != null && !"like".equals(type) && !"comment".equals(type);
        boolean blankPosition = throughId != null && throughId.isBlank();
        if (missingPair || invalidType || blankPosition) {
            throw CommunityException.invalid("请选择有效的通知类别和读取位置");
        }
        notifications.markRead(user, type, throughId);
    }

    private void add(String recipient, String actor, String type, String postId, String commentId, String content) {
        if (recipient.equals(actor) || "campus".equals(recipient)) {
            return;
        }
        NotificationEntity event = notifications.add(recipient, actor, type, postId, commentId, content);
        if ("comment".equals(type)) {
            port.send(event);
        }
    }
}
