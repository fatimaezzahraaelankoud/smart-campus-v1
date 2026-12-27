package ma.smartcampus.teacher;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.teacher.api.CourseRequest;
import ma.smartcampus.teacher.api.EnrollmentRequest;
import ma.smartcampus.teacher.api.GradeRequest;
import ma.smartcampus.teacher.repository.CourseEnrollmentRepository;
import ma.smartcampus.teacher.repository.CourseGradeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AcademicServiceIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    CourseEnrollmentRepository enrollments;

    @Autowired
    CourseGradeRepository grades;

    @Test
    void student_enrollment_requires_teacher_approval_before_grade_is_visible() throws Exception {
        UUID teacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        JsonNode course = createCourse(teacherId, "ACADEMIC-101");
        String courseId = course.get("id").asText();

        MvcResult requestResult = mockMvc.perform(post("/api/v1/enrollments")
                        .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(UUID.fromString(courseId)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andReturn();
        JsonNode enrollment = objectMapper.readTree(requestResult.getResponse().getContentAsString());
        UUID enrollmentId = UUID.fromString(enrollment.get("id").asText());

        mockMvc.perform(post("/api/v1/enrollments")
                        .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(UUID.fromString(courseId)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ENROLLMENT_EXISTS"));

        mockMvc.perform(put("/api/v1/grades")
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gradeRequest(courseId, studentId, "17.50")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STUDENT_NOT_ENROLLED"));

        mockMvc.perform(patch("/api/v1/enrollments/" + enrollmentId)
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENROLLED"));

        mockMvc.perform(put("/api/v1/grades")
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gradeRequest(courseId, studentId, "17.50")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(17.5));

        mockMvc.perform(get("/api/v1/grades/me")
                        .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].courseCode").value("ACADEMIC-101"))
                .andExpect(jsonPath("$[0].score").value(17.5));

        assertThat(enrollments.count()).isGreaterThanOrEqualTo(1);
        assertThat(grades.findAll()).anySatisfy(grade ->
                assertThat(grade.getScore()).isEqualByComparingTo(new BigDecimal("17.50")));
    }

    @Test
    void another_teacher_cannot_read_or_grade_a_course_they_do_not_manage() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID otherTeacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        JsonNode course = createCourse(ownerId, "ACADEMIC-102");
        UUID courseId = UUID.fromString(course.get("id").asText());

        mockMvc.perform(get("/api/v1/enrollments?courseId=" + courseId)
                        .with(jwt().jwt(token -> token.subject(otherTeacherId.toString()).claim("role", "ENSEIGNANT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        mockMvc.perform(put("/api/v1/grades")
                        .with(jwt().jwt(token -> token.subject(otherTeacherId.toString()).claim("role", "ENSEIGNANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(gradeRequest(courseId.toString(), studentId, "15.00")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));
    }

    @Test
    void students_cannot_list_or_decide_enrollments_for_a_course() throws Exception {
        UUID teacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID otherStudentId = UUID.randomUUID();
        JsonNode course = createCourse(teacherId, "ACADEMIC-103");
        UUID courseId = UUID.fromString(course.get("id").asText());
        MvcResult requested = mockMvc.perform(post("/api/v1/enrollments")
                        .with(jwt().jwt(token -> token.subject(otherStudentId.toString()).claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EnrollmentRequest(courseId))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID enrollmentId = UUID.fromString(objectMapper.readTree(
                requested.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(get("/api/v1/enrollments?courseId=" + courseId)
                        .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("role", "ETUDIANT"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/enrollments/" + enrollmentId)
                        .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true}"))
                .andExpect(status().isForbidden());
    }

    private JsonNode createCourse(UUID teacherId, String code) throws Exception {
        String body = objectMapper.writeValueAsString(new CourseRequest(
                code, "Academic test course", "Description", "TEST", 1, null));
        MvcResult result = mockMvc.perform(post("/api/v1/courses")
                        .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT")))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String gradeRequest(String courseId, UUID studentId, String score) throws Exception {
        return objectMapper.writeValueAsString(new GradeRequest(
                UUID.fromString(courseId), studentId, new BigDecimal(score), "Démonstration"));
    }
}
