package ma.smartcampus.teacher;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.common.event.EventEnvelope;
import ma.smartcampus.common.event.Topics;
import ma.smartcampus.teacher.domain.TeacherProfile;
import ma.smartcampus.teacher.repository.TeacherProfileRepository;
import ma.smartcampus.teacher.service.UserCreatedEventHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TeacherServiceIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    TeacherProfileRepository teachers;

    @Autowired
    UserCreatedEventHandler eventHandler;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void teacher_can_read_own_profile_and_student_role_is_rejected() throws Exception {
        UUID teacherId = UUID.randomUUID();
        String email = teacherId + "@campus.ma";
        teachers.save(new TeacherProfile(teacherId, email, "Campus Teacher"));

        mockMvc.perform(get("/api/v1/teachers/me")
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT"))))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.email").value(email));

        mockMvc.perform(get("/api/v1/teachers/me")
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TEACHER_ACCESS_DENIED"));
    }

    @Test
    void user_created_events_create_only_teacher_profiles_and_are_idempotent() throws Exception {
        UUID teacherId = UUID.randomUUID();
        long initialCount = teachers.count();
        String email = teacherId + "@campus.ma";
        String teacherEvent = objectMapper.writeValueAsString(EventEnvelope.of(Topics.USER_CREATED,
                "auth-service", null, new UserPayload(teacherId, email, "Teacher", "ENSEIGNANT")));
        String studentEvent = objectMapper.writeValueAsString(EventEnvelope.of(Topics.USER_CREATED,
                "auth-service", null, new UserPayload(UUID.randomUUID(), "student@campus.ma", "Student", "ETUDIANT")));

        eventHandler.handle(teacherEvent);
        eventHandler.handle(teacherEvent);
        eventHandler.handle(studentEvent);

        assertThat(teachers.findById(teacherId)).isPresent()
                .get().extracting(TeacherProfile::getEmail).isEqualTo(email);
        assertThat(teachers.count()).isEqualTo(initialCount + 1);
    }

    @Test
    void teacher_directory_is_paginated_and_requires_authentication() throws Exception {
        mockMvc.perform(get("/api/v1/teachers"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/teachers?page=0&size=10")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(10));
    }

    private record UserPayload(UUID userId, String email, String fullName, String role) {
    }
}
