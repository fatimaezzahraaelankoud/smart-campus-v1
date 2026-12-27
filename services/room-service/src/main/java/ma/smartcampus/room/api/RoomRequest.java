package ma.smartcampus.room.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.smartcampus.room.domain.RoomType;

import java.util.UUID;

public record RoomRequest(
        @NotNull UUID buildingId,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,20}") String code,
        @NotBlank @Size(max = 120) String name,
        @Min(1) @Max(1000) int capacity,
        @NotNull RoomType type) {
}
