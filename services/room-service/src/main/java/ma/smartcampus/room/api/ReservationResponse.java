package ma.smartcampus.room.api;

import ma.smartcampus.room.domain.ReservationStatus;
import ma.smartcampus.room.domain.RoomReservation;

import java.time.Instant;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID roomId,
        String roomName,
        UUID requesterId,
        String purpose,
        Instant startsAt,
        Instant endsAt,
        ReservationStatus status,
        String decisionNote) {

    public static ReservationResponse from(RoomReservation reservation) {
        return new ReservationResponse(reservation.getId(), reservation.getRoom().getId(),
                reservation.getRoom().getName(), reservation.getRequesterId(), reservation.getPurpose(),
                reservation.getStartsAt(), reservation.getEndsAt(), reservation.getStatus(),
                reservation.getDecisionNote());
    }
}
