package edu.scnu.campuswall.domain.notification.service.impl;

import edu.scnu.campuswall.domain.notification.service.INotificationService;

import edu.scnu.campuswall.types.exception.BusinessException;
import edu.scnu.campuswall.types.paging.PagePositionVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRepository;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import org.springframework.stereotype.Service;
import edu.scnu.campuswall.domain.notification.model.valobj.NotificationTypeEnumVO;
import edu.scnu.campuswall.domain.notification.model.valobj.NotificationUnreadChangedVO;
import org.springframework.context.ApplicationEventPublisher;

@Service
public class NotificationServiceImpl implements INotificationService {
    private final INotificationRepository notifications;
    private final ApplicationEventPublisher events;

    public NotificationServiceImpl(INotificationRepository notifications, ApplicationEventPublisher events) {
        this.notifications = notifications;
        this.events = events;
    }

    @Override
    public void like(String recipient, String actor, String postId, String commentId, String content, boolean active) {
        if (!active) {
            notifications.removeLike(recipient, actor, postId, commentId);
            events.publishEvent(new NotificationUnreadChangedVO(recipient));
        } else {
            add(recipient, actor, NotificationTypeEnumVO.LIKE.code(), postId, commentId, content);
        }
    }

    @Override
    public void comment(String recipient, String actor, String postId, String commentId, String content) {
        add(recipient, actor, NotificationTypeEnumVO.COMMENT.code(), postId, commentId, content);
    }

    @Override
    public PageVO<NotificationEntity> list(String user, String type, boolean unreadOnly, int page, int size, PagePositionVO cursor) {
        if (!NotificationTypeEnumVO.supports(type)) {
            throw BusinessException.invalid("请选择有效的通知类别");
        }
        return notifications.findByRecipient(user, type, unreadOnly, page, size, cursor);
    }

    @Override
    public long unreadCount(String user, String type) {
        if (!NotificationTypeEnumVO.supports(type)) {
            throw BusinessException.invalid("请选择有效的通知类别");
        }
        return notifications.countUnread(user, type);
    }

    @Override
    public void markRead(String user, String type, String throughId) {
        boolean missingPair = (type == null) != (throughId == null);
        boolean invalidType = type != null && !NotificationTypeEnumVO.supports(type);
        boolean blankPosition = throughId != null && throughId.isBlank();
        if (missingPair || invalidType || blankPosition) {
            throw BusinessException.invalid("请选择有效的通知类别和读取位置");
        }
        notifications.markRead(user, type, throughId);
        events.publishEvent(new NotificationUnreadChangedVO(user));
    }

    private void add(String recipient, String actor, String type, String postId, String commentId, String content) {
        if (recipient.equals(actor) || "campus".equals(recipient)) {
            return;
        }
        notifications.add(recipient, actor, type, postId, commentId, content);
        events.publishEvent(new NotificationUnreadChangedVO(recipient));
    }
}
