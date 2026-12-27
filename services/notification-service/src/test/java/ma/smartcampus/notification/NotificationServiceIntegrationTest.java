package ma.smartcampus.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.common.event.EventEnvelope;
import ma.smartcampus.common.event.Topics;
import ma.smartcampus.notification.repository.NotificationRepository;
import ma.smartcampus.notification.service.CampusEventNotificationHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationServiceIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    NotificationRepository notifications;

    @Autowired
    CampusEventNotificationHandler eventHandler;

    @Test
    void notifications_are_idempotent_private_and_mark_read_updates_unread_count() throws Exception {
        UUID userId = UUID.randomUUID();
        EventEnvelope<UserPayload> event = EventEnvelope.of(Topics.USER_CREATED, "auth-service", null,
                new UserPayload(userId));
        String message = objectMapper.writeValueAsString(event);

        eventHandler.handle(message);
        eventHandler.handle(message);
        assertThat(notifications.countByUserId(userId)).isEqualTo(1);
        assertThat(notifications.countByUserIdAndReadAtIsNull(userId)).isEqualTo(1);

        MvcResult list = mockMvc.perform(get("/api/v1/notifications")
                        .with(jwt().jwt(token -> token.subject(userId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andReturn();
        UUID notificationId = UUID.fromString(objectMapper.readTree(list.getResponse().getContentAsString())
                .get("content").get(0).get("id").asText());

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .with(jwt().jwt(token -> token.subject(userId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));

        mockMvc.perform(patch("/api/v1/notifications/" + notificationId + "/read")
                        .with(jwt().jwt(token -> token.subject(userId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(patch("/api/v1/notifications/" + notificationId + "/read")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .with(jwt().jwt(token -> token.subject(userId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void course_announcements_create_private_idempotent_notifications_for_each_recipient() throws Exception {
        UUID firstStudentId = UUID.randomUUID();
        UUID secondStudentId = UUID.randomUUID();
        EventEnvelope<AnnouncementPayload> event = EventEnvelope.of(Topics.COURSE_ANNOUNCEMENT,
                "teacher-service", null,
                new AnnouncementPayload(UUID.randomUUID(), "Cours déplacé", "La séance change de salle.",
                        List.of(firstStudentId, secondStudentId)));
        String message = objectMapper.writeValueAsString(event);

        eventHandler.handle(message);
        eventHandler.handle(message);

        assertThat(notifications.countByUserIdAndType(firstStudentId, Topics.COURSE_ANNOUNCEMENT)).isEqualTo(1);
        assertThat(notifications.countByUserIdAndType(secondStudentId, Topics.COURSE_ANNOUNCEMENT)).isEqualTo(1);
    }

    private record UserPayload(UUID userId) {
    }

    private record AnnouncementPayload(UUID courseId, String title, String message, List<UUID> recipientIds) {
    }
}
