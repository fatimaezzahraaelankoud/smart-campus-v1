package ma.smartcampus.student.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ma.smartcampus.student.domain.StudentStatus;

import java.util.UUID;

public record StudentUpdateRequest(
        @NotBlank @Size(min = 2, max = 120) String fullName,
        UUID departmentId,
        @Min(1) @Max(8) Integer yearOfStudy,
        @NotNull StudentStatus status) {
}
