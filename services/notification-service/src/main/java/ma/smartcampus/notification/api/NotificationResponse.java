package ma.smartcampus.notification.api;

import ma.smartcampus.notification.domain.NotificationRecord;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        String type,
        String title,
        String message,
        Instant createdAt,
        Instant readAt,
        boolean read) {

    public static NotificationResponse from(NotificationRecord notification) {
        return new NotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getMessage(), notification.getCreatedAt(), notification.getReadAt(),
                notification.isRead());
    }
}
