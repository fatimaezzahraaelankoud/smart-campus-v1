package ma.smartcampus.teacher.api;

import ma.smartcampus.teacher.domain.CourseEnrollment;
import ma.smartcampus.teacher.domain.EnrollmentStatus;

import java.time.Instant;
import java.util.UUID;

public record EnrollmentResponse(UUID id, UUID courseId, String courseCode, String courseTitle,
                                 UUID studentId, EnrollmentStatus status, Instant createdAt) {

    public static EnrollmentResponse from(CourseEnrollment enrollment) {
        return new EnrollmentResponse(enrollment.getId(), enrollment.getCourse().getId(),
                enrollment.getCourse().getCode(), enrollment.getCourse().getTitle(),
                enrollment.getStudentId(), enrollment.getStatus(), enrollment.getCreatedAt());
    }
}
