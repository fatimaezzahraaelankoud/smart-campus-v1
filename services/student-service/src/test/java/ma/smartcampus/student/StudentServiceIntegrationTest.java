package ma.smartcampus.student;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.common.event.EventEnvelope;
import ma.smartcampus.common.event.Topics;
import ma.smartcampus.student.domain.StudentProfile;
import ma.smartcampus.student.repository.StudentProfileRepository;
import ma.smartcampus.student.service.UserCreatedEventHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class StudentServiceIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    StudentProfileRepository students;

    @Autowired
    UserCreatedEventHandler eventHandler;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void student_can_read_own_profile_but_not_another_students_profile() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        students.save(new StudentProfile(ownerId, "owner@campus.ma", "Owner Student"));
        students.save(new StudentProfile(otherId, "other@campus.ma", "Other Student"));

        mockMvc.perform(get("/api/v1/students/me")
                        .with(jwt().jwt(token -> token.subject(ownerId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(ownerId.toString()));

        mockMvc.perform(get("/api/v1/students/" + otherId)
                        .with(jwt().jwt(token -> token.subject(ownerId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("STUDENT_ACCESS_DENIED"));
    }

    @Test
    void non_admin_cannot_list_all_student_profiles() throws Exception {
        mockMvc.perform(get("/api/v1/students")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                                .claim("role", "ETUDIANT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
    }

    @Test
    void unauthenticated_requests_are_rejected() throws Exception {
        mockMvc.perform(get("/api/v1/students/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void user_created_event_processing_is_idempotent() throws Exception {
        UUID userId = UUID.randomUUID();
        EventEnvelope<UserPayload> event = EventEnvelope.of(Topics.USER_CREATED, "auth-service", null,
                new UserPayload(userId, "new@campus.ma", "New Student", "ETUDIANT"));
        String message = objectMapper.writeValueAsString(event);

        eventHandler.handle(message);
        eventHandler.handle(message);

        assertThat(students.findById(userId)).isPresent()
                .get().extracting(StudentProfile::getEmail).isEqualTo("new@campus.ma");
    }

    @Test
    void department_list_requires_a_token_and_admin_can_create_department() throws Exception {
        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/departments")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"INFO","name":"Informatique","active":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("INFO"));
    }

    private record UserPayload(UUID userId, String email, String fullName, String role) {
    }
}
