package ma.smartcampus.room.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BuildingRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{2,20}") String code,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 240) String address) {
}
