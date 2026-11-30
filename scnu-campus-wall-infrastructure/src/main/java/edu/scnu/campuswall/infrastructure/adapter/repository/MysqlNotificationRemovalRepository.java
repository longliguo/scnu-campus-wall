package edu.scnu.campuswall.infrastructure.adapter.repository;

import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRemovalRepository;
import edu.scnu.campuswall.infrastructure.dao.INotificationDao;
import edu.scnu.campuswall.infrastructure.dao.IProfileDao;
import org.springframework.stereotype.Repository;
import java.util.Objects;

@Repository
public class MysqlNotificationRemovalRepository implements INotificationRemovalRepository {
    private final INotificationDao notifications;
    private final IProfileDao users;
    public MysqlNotificationRemovalRepository(INotificationDao notifications, IProfileDao users) {
        this.notifications = notifications;
        this.users = users;
    }
    @Override
    public void removeUser(String user) { notifications.deleteNotificationsByUser(Objects.requireNonNull(users.getUserIdByCode(user))); }
    @Override
    public void removeDeletedContent(String postId) { notifications.deleteNotificationsByDeletedContent(postId); }
}
