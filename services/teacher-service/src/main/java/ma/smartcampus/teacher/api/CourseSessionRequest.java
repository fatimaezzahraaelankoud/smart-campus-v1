package ma.smartcampus.teacher.api;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record CourseSessionRequest(
        @NotNull UUID courseId,
        UUID roomId,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt) {
}
