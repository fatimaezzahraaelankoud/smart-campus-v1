package ma.smartcampus.teacher.api;

import ma.smartcampus.teacher.domain.TeacherProfile;

import java.util.UUID;

public record TeacherResponse(UUID userId, String email, String fullName, boolean active) {

    public static TeacherResponse from(TeacherProfile profile) {
        return new TeacherResponse(profile.getUserId(), profile.getEmail(),
                profile.getFullName(), profile.isActive());
    }
}
