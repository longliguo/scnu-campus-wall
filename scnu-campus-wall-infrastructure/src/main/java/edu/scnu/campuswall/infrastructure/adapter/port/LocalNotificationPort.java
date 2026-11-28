package edu.scnu.campuswall.infrastructure.adapter.port;

import edu.scnu.campuswall.domain.notification.adapter.port.INotificationPort;
import edu.scnu.campuswall.domain.notification.model.entity.NotificationEntity;
import org.springframework.stereotype.Component;

@Component
public class LocalNotificationPort implements INotificationPort {
    @Override
    public void send(NotificationEntity event) {
        // The local profile delivers the in-app notification without calling WeChat.
    }
}
