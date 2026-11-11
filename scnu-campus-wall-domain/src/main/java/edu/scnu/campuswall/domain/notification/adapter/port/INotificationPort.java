package edu.scnu.campuswall.domain.notification.adapter.port;

import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;

public interface INotificationPort {
    void send(NotificationEntity event);
}
