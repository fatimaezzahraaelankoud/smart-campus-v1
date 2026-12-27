package ma.smartcampus.teacher;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.teacher.domain.TeacherProfile;
import ma.smartcampus.teacher.repository.CourseRepository;
import ma.smartcampus.teacher.repository.CourseSessionRepository;
import ma.smartcampus.teacher.repository.TeacherProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CourseTimetableIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    CourseRepository courses;

    @Autowired
    CourseSessionRepository sessions;

    @Autowired
    TeacherProfileRepository teachers;

    @Test
    void teacher_can_create_course_and_timetable_rejects_overlapping_teacher_sessions() throws Exception {
        UUID teacherId = UUID.randomUUID();
        JsonNode course = createCourse(teacherId, "ENSEIGNANT", null, "MATH-101");
        Instant start = Instant.parse("2032-03-10T09:00:00Z");
        UUID roomId = UUID.randomUUID();
        createSession(teacherId, "ENSEIGNANT", course.get("id").asText(), roomId, start,
                start.plusSeconds(3600)).andExpect(status().isCreated());

        JsonNode secondCourse = createCourse(teacherId, "ENSEIGNANT", null, "MATH-102");
        createSession(teacherId, "ENSEIGNANT", secondCourse.get("id").asText(), UUID.randomUUID(),
                start.plusSeconds(1800), start.plusSeconds(5400))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEACHER_ALREADY_SCHEDULED"));

        mockMvc.perform(get("/api/v1/timetable")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].courseCode").value("MATH-101"));

        mockMvc.perform(get("/api/v1/timetable").param("from", start.toString())
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].courseCode").value("MATH-101"));
    }

    @Test
    void room_conflicts_are_rejected_even_for_different_teachers() throws Exception {
        UUID firstTeacher = UUID.randomUUID();
        UUID secondTeacher = UUID.randomUUID();
        JsonNode firstCourse = createCourse(firstTeacher, "ENSEIGNANT", null, "ROOM-101");
        JsonNode secondCourse = createCourse(secondTeacher, "ENSEIGNANT", null, "ROOM-102");
        Instant start = Instant.parse("2032-03-11T09:00:00Z");

        UUID roomId = UUID.randomUUID();
        createSession(firstTeacher, "ENSEIGNANT", firstCourse.get("id").asText(), roomId, start,
                start.plusSeconds(3600)).andExpect(status().isCreated());
        createSession(secondTeacher, "ENSEIGNANT", secondCourse.get("id").asText(), roomId,
                start.plusSeconds(1200), start.plusSeconds(2400))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_ALREADY_SCHEDULED"));
    }

    @Test
    void students_cannot_create_courses_and_admin_must_assign_an_existing_teacher() throws Exception {
        String request = courseRequest("ADMIN-101", null);
        mockMvc.perform(post("/api/v1/courses")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_MANAGER_REQUIRED"));

        UUID adminId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/courses")
                        .with(jwt().jwt(token -> token.subject(adminId.toString()).claim("role", "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_COURSE_TEACHER"));

        UUID teacherId = UUID.randomUUID();
        teachers.save(new TeacherProfile(teacherId, teacherId + "@campus.ma", "Assigned Teacher"));
        JsonNode course = createCourse(adminId, "ADMIN", teacherId, "ADMIN-102");
        assertThat(courses.findById(UUID.fromString(course.get("id").asText()))
                .orElseThrow().getTeacherId()).isEqualTo(teacherId);
    }

    private JsonNode createCourse(UUID requesterId, String role, UUID teacherId, String code) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/courses")
                        .with(jwt().jwt(token -> token.subject(requesterId.toString()).claim("role", role)))
                        .contentType(MediaType.APPLICATION_JSON).content(courseRequest(code, teacherId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private org.springframework.test.web.servlet.ResultActions createSession(
            UUID requesterId, String role, String courseId, UUID roomId, Instant startsAt, Instant endsAt)
            throws Exception {
        String body = objectMapper.writeValueAsString(new SessionBody(
                UUID.fromString(courseId), roomId, startsAt, endsAt));
        return mockMvc.perform(post("/api/v1/timetable")
                .with(jwt().jwt(token -> token.subject(requesterId.toString()).claim("role", role)))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String courseRequest(String code, UUID teacherId) throws Exception {
        return objectMapper.writeValueAsString(new CourseBody(
                code, "Foundations of Smart Campus", "Course description", "CS", 1, teacherId));
    }

    private record CourseBody(String code, String title, String description, String departmentCode,
                              int studyYear, UUID teacherId) {
    }

    private record SessionBody(UUID courseId, UUID roomId, Instant startsAt, Instant endsAt) {
    }
}
