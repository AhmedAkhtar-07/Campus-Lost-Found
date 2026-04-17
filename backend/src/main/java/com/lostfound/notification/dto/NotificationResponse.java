package com.lostfound.notification.dto;

import com.lostfound.notification.Notification;
import com.lostfound.notification.NotificationType;

import java.time.Instant;

public record NotificationResponse(
    Long id,
    NotificationType type,
    String title,
    String body,
    String link,
    boolean read,
    Instant createdAt
) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
            n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
            n.isRead(), n.getCreatedAt()
        );
    }
}
