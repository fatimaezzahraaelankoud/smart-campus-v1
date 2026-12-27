package ma.smartcampus.teacher.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CourseAnnouncementRequest(
        @NotBlank @Size(max = 160) String title,
        @NotBlank @Size(max = 1000) String message) {
}
