package edu.scnu.campuswall.domain.notification.service;

public interface INotificationRemovalService {
    void removeUser(String user);
    void removeDeletedContent(String postId);
}
