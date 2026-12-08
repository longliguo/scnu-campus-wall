package edu.scnu.campuswall.cases.community.impl;

import edu.scnu.campuswall.cases.community.IInboxSummaryCase;
import edu.scnu.campuswall.cases.community.model.InboxCountsView;
import edu.scnu.campuswall.domain.chat.service.IChatService;
import edu.scnu.campuswall.domain.notification.service.INotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InboxSummaryCaseImpl implements IInboxSummaryCase {
    private final INotificationService notifications;
    private final IChatService chats;

    public InboxSummaryCaseImpl(INotificationService notifications, IChatService chats) {
        this.notifications = notifications;
        this.chats = chats;
    }

    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public InboxCountsView counts(String user) {
        // 提交回调中的原事务资源尚未释放，使用新事务读取一致的已提交快照。
        return new InboxCountsView(notifications.unreadCount(user, "like"),
                notifications.unreadCount(user, "comment"), chats.unreadCount(user));
    }
}
