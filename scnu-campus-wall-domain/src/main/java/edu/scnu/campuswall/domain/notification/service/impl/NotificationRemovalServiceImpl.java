package edu.scnu.campuswall.domain.notification.service.impl;

import edu.scnu.campuswall.domain.notification.adapter.repository.INotificationRemovalRepository;
import edu.scnu.campuswall.domain.notification.service.INotificationRemovalService;
import org.springframework.stereotype.Service;

@Service
public class NotificationRemovalServiceImpl implements INotificationRemovalService {
    private final INotificationRemovalRepository repository;
    public NotificationRemovalServiceImpl(INotificationRemovalRepository repository) { this.repository = repository; }
    @Override
    public void removeDeletedContent(String postId) { repository.removeDeletedContent(postId); }

    @Override
    public void removeUser(String user) { repository.removeUser(user); }
}
