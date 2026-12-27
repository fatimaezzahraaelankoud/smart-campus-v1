package ma.smartcampus.teacher.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.event.Topics;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.teacher.domain.ProcessedEvent;
import ma.smartcampus.teacher.repository.ProcessedEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserCreatedEventHandler {

    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEvents;
    private final TeacherService teachers;

    public UserCreatedEventHandler(ObjectMapper objectMapper,
                                   ProcessedEventRepository processedEvents,
                                   TeacherService teachers) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
        this.teachers = teachers;
    }

    @Transactional
    public void handle(String message) {
        JsonNode event;
        try {
            event = objectMapper.readTree(message);
        } catch (IOException e) {
            throw ApiException.badRequest("INVALID_USER_EVENT", "Événement utilisateur JSON invalide");
        }
        UUID eventId = parseUuid(event.path("eventId").asText(null));
        String eventType = event.path("eventType").asText();
        if (!Topics.USER_CREATED.equals(eventType) && !Topics.USER_ROLE_CHANGED.equals(eventType)
                && !"user.created".equals(eventType)) {
            throw ApiException.badRequest("INVALID_USER_EVENT", "Type d'événement utilisateur inattendu");
        }
        if (processedEvents.existsById(eventId)) {
            return;
        }

        JsonNode payload = event.path("payload");
        if (Roles.ENSEIGNANT.equals(payload.path("role").asText())) {
            UUID userId = parseUuid(payload.path("userId").asText(null));
            String email = payload.path("email").asText(null);
            String fullName = payload.path("fullName").asText(null);
            if (email == null || email.isBlank() || fullName == null || fullName.isBlank()) {
                throw ApiException.badRequest("INVALID_USER_EVENT", "Identité enseignant absente de l'événement");
            }
            teachers.addProfile(userId, email.trim().toLowerCase(Locale.ROOT), fullName.trim());
        }
        processedEvents.save(new ProcessedEvent(eventId, eventType, Instant.now()));
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.badRequest("INVALID_USER_EVENT", "Identifiant utilisateur invalide");
        }
    }
}
