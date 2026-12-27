package ma.smartcampus.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.event.Topics;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class CampusEventNotificationHandler {

    private final ObjectMapper objectMapper;
    private final NotificationService notifications;

    public CampusEventNotificationHandler(ObjectMapper objectMapper, NotificationService notifications) {
        this.objectMapper = objectMapper;
        this.notifications = notifications;
    }

    public void handle(String message) {
        JsonNode event;
        try {
            event = objectMapper.readTree(message);
        } catch (IOException e) {
            throw ApiException.badRequest("INVALID_CAMPUS_EVENT", "Événement Kafka JSON invalide");
        }

        UUID eventId = parseUuid(event.path("eventId").asText(null));
        String eventType = event.path("eventType").asText();
        JsonNode payload = event.path("payload");
        if (Topics.COURSE_ANNOUNCEMENT.equals(eventType)) {
            handleCourseAnnouncement(eventId, payload);
            return;
        }
        UUID userId = parseUuid(payload.path("userId").asText(null));
        String title;
        String body;
        if (Topics.USER_CREATED.equals(eventType)) {
            title = "Bienvenue sur Smart Campus";
            body = "Votre compte campus est prêt.";
        } else if (Topics.EVENT_REGISTRATION_PROMOTED.equals(eventType)) {
            title = "Votre inscription est confirmée";
            body = "Une place s'est libérée sur la liste d'attente.";
        } else {
            throw ApiException.badRequest("UNSUPPORTED_CAMPUS_EVENT", "Type d'événement non pris en charge");
        }

        notifications.create(userId, eventId, eventType, title, body);
    }

    private void handleCourseAnnouncement(UUID eventId, JsonNode payload) {
        String title = payload.path("title").asText();
        String message = payload.path("message").asText();
        JsonNode recipients = payload.path("recipientIds");
        if (title.isBlank() || message.isBlank() || !recipients.isArray()) {
            throw ApiException.badRequest("INVALID_CAMPUS_EVENT", "Annonce de cours incomplète");
        }
        for (JsonNode recipient : recipients) {
            UUID userId = parseUuid(recipient.asText(null));
            UUID notificationId = UUID.nameUUIDFromBytes(
                    (eventId + ":" + userId).getBytes(StandardCharsets.UTF_8));
            notifications.create(userId, notificationId, Topics.COURSE_ANNOUNCEMENT, title, message);
        }
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.badRequest("INVALID_CAMPUS_EVENT", "Identifiant utilisateur ou événement invalide");
        }
    }
}
