package edu.scnu.campuswall.domain.notification.adapter.repository;

public interface INotificationRemovalRepository {
    void removeUser(String user);
    void removeDeletedContent(String postId);
}
