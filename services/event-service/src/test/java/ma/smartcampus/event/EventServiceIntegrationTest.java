package ma.smartcampus.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.event.api.EventRequest;
import ma.smartcampus.event.repository.CampusEventRepository;
import ma.smartcampus.event.repository.EventRegistrationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EventServiceIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    CampusEventRepository events;

    @Autowired
    EventRegistrationRepository registrations;

    @Test
    void full_event_waitlist_promotes_the_next_participant_on_cancellation() throws Exception {
        UUID teacherId = UUID.randomUUID();
        UUID firstStudentId = UUID.randomUUID();
        UUID secondStudentId = UUID.randomUUID();
        UUID eventId = createPublishedEvent(teacherId, 1);

        register(eventId, firstStudentId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
        register(eventId, secondStudentId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITLISTED"));

        mockMvc.perform(delete("/api/v1/events/" + eventId + "/registrations/me")
                        .with(jwt().jwt(token -> token.subject(firstStudentId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/events/" + eventId + "/registrations/me")
                        .with(jwt().jwt(token -> token.subject(secondStudentId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        register(eventId, secondStudentId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_REGISTERED"));

        assertThat(events.findById(eventId)).isPresent();
        assertThat(registrations.count()).isEqualTo(2);
    }

    @Test
    void only_admin_can_publish_and_students_cannot_create_drafts() throws Exception {
        EventRequest request = eventRequest(10);
        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EVENT_CREATOR_REQUIRED"));
    }

    @Test
    void teachers_cannot_register_for_student_events() throws Exception {
        UUID teacherId = UUID.randomUUID();
        UUID eventId = createPublishedEvent(UUID.randomUUID(), 1);

        mockMvc.perform(post("/api/v1/events/" + eventId + "/registrations")
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EVENT_PARTICIPANT_REQUIRED"));

        assertThat(registrations.countByEvent_IdAndStatus(eventId,
                ma.smartcampus.event.domain.RegistrationStatus.CONFIRMED)).isZero();
    }

    private UUID createPublishedEvent(UUID teacherId, int capacity) throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eventRequest(capacity))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn();
        JsonNode event = objectMapper.readTree(created.getResponse().getContentAsString());
        UUID eventId = UUID.fromString(event.get("id").asText());

        mockMvc.perform(post("/api/v1/events/" + eventId + "/publish")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
        return eventId;
    }

    private org.springframework.test.web.servlet.ResultActions register(UUID eventId, UUID studentId) throws Exception {
        return mockMvc.perform(post("/api/v1/events/" + eventId + "/registrations")
                .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("role", "ETUDIANT"))));
    }

    private EventRequest eventRequest(int capacity) {
        Instant start = Instant.now().plus(Duration.ofDays(2));
        return new EventRequest("Campus event", "Event details", "Main hall", start,
                start.plus(Duration.ofHours(2)), capacity);
    }
}
