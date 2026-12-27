package ma.smartcampus.student.api;

import ma.smartcampus.student.domain.StudentProfile;
import ma.smartcampus.student.domain.StudentStatus;

import java.util.UUID;

public record StudentResponse(
        UUID userId,
        String email,
        String fullName,
        StudentStatus status,
        UUID departmentId,
        String departmentName,
        Integer yearOfStudy) {

    public static StudentResponse from(StudentProfile profile) {
        return new StudentResponse(profile.getUserId(), profile.getEmail(), profile.getFullName(),
                profile.getStatus(),
                profile.getDepartment() == null ? null : profile.getDepartment().getId(),
                profile.getDepartment() == null ? null : profile.getDepartment().getName(),
                profile.getYearOfStudy());
    }
}
