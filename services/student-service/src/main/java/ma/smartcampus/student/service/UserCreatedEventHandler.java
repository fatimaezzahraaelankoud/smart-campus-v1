package ma.smartcampus.student.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.event.Topics;
import ma.smartcampus.student.domain.ProcessedEvent;
import ma.smartcampus.student.domain.StudentProfile;
import ma.smartcampus.student.repository.ProcessedEventRepository;
import ma.smartcampus.student.repository.StudentProfileRepository;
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
    private final StudentProfileRepository students;

    public UserCreatedEventHandler(ObjectMapper objectMapper,
                                   ProcessedEventRepository processedEvents,
                                   StudentProfileRepository students) {
        this.objectMapper = objectMapper;
        this.processedEvents = processedEvents;
        this.students = students;
    }

    @Transactional
    public void handle(String message) {
        JsonNode event;
        try {
            event = objectMapper.readTree(message);
        } catch (IOException e) {
            throw ApiException.badRequest("INVALID_USER_EVENT", "Événement utilisateur JSON invalide");
        }

        UUID eventId = parseUuid(event.path("eventId").asText(null), "eventId");
        String eventType = event.path("eventType").asText();
        if (!"user.created".equals(eventType) && !Topics.USER_CREATED.equals(eventType)
                && !Topics.USER_ROLE_CHANGED.equals(eventType)) {
            throw ApiException.badRequest("INVALID_USER_EVENT", "Type d'événement utilisateur inattendu");
        }
        if (processedEvents.existsById(eventId)) {
            return;
        }

        JsonNode payload = event.path("payload");
        UUID userId = parseUuid(payload.path("userId").asText(null), "payload.userId");
        String email = payload.path("email").asText(null);
        String fullName = payload.path("fullName").asText(null);
        if (email == null || email.isBlank() || fullName == null || fullName.isBlank()) {
            throw ApiException.badRequest("INVALID_USER_EVENT", "L'événement doit contenir l'identité de l'utilisateur");
        }

        if ("ETUDIANT".equals(payload.path("role").asText()) && !students.existsById(userId)) {
            students.save(new StudentProfile(userId, email.trim().toLowerCase(Locale.ROOT), fullName.trim()));
        }
        processedEvents.save(new ProcessedEvent(eventId, eventType, Instant.now()));
    }

    private static UUID parseUuid(String value, String field) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.badRequest("INVALID_USER_EVENT", "Identifiant invalide dans " + field);
        }
    }
}
