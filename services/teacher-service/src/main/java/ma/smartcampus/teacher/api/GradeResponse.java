package ma.smartcampus.teacher.api;

import ma.smartcampus.teacher.domain.CourseGrade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record GradeResponse(UUID id, UUID courseId, String courseCode, String courseTitle,
                            UUID studentId, BigDecimal score, String feedback, Instant updatedAt) {

    public static GradeResponse from(CourseGrade grade) {
        return new GradeResponse(grade.getId(), grade.getCourse().getId(), grade.getCourse().getCode(),
                grade.getCourse().getTitle(), grade.getStudentId(), grade.getScore(),
                grade.getFeedback(), grade.getUpdatedAt());
    }
}
