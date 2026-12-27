package ma.smartcampus.room.api;

import jakarta.validation.constraints.Size;

public record ReservationDecisionRequest(boolean approved, @Size(max = 500) String note) {
}
