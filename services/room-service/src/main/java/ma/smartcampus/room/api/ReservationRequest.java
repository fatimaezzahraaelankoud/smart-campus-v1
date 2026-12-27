package ma.smartcampus.room.api;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record ReservationRequest(
        @NotNull UUID roomId,
        @NotBlank @Size(max = 200) String purpose,
        @NotNull @Future Instant startsAt,
        @NotNull @Future Instant endsAt) {
}
