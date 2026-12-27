package ma.smartcampus.auth.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.auth.domain.OutboxEvent;
import ma.smartcampus.auth.domain.UserAccount;
import ma.smartcampus.auth.repository.OutboxEventRepository;
import ma.smartcampus.common.event.EventEnvelope;
import ma.smartcampus.common.event.Topics;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class OutboxService {

    private final OutboxEventRepository outbox;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventRepository outbox, ObjectMapper objectMapper) {
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void recordUserCreated(UserAccount user) {
        recordUserEvent(user, Topics.USER_CREATED);
    }

    @Transactional
    public void recordUserRoleChanged(UserAccount user) {
        recordUserEvent(user, Topics.USER_ROLE_CHANGED);
    }

    private void recordUserEvent(UserAccount user, String topic) {
        EventEnvelope<Map<String, Object>> event = EventEnvelope.of(topic, "auth-service", null,
                Map.of("userId", user.getId(), "email", user.getEmail(),
                        "fullName", user.getFullName(), "role", user.getRole().claimValue()));
        try {
            outbox.save(new OutboxEvent(event.eventId(), topic, user.getId().toString(),
                    objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Impossible de sérialiser l'événement utilisateur", e);
        }
    }
}
