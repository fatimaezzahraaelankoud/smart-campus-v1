package ma.smartcampus.room.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.room.api.ReservationDecisionRequest;
import ma.smartcampus.room.api.ReservationRequest;
import ma.smartcampus.room.api.ReservationResponse;
import ma.smartcampus.room.domain.ReservationStatus;
import ma.smartcampus.room.domain.RoomStatus;
import ma.smartcampus.room.domain.RoomReservation;
import ma.smartcampus.room.repository.RoomRepository;
import ma.smartcampus.room.repository.RoomReservationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ReservationService {

    private static final List<ReservationStatus> BLOCKING_STATUSES =
            List.of(ReservationStatus.REQUESTED, ReservationStatus.APPROVED);

    private final RoomRepository rooms;
    private final RoomReservationRepository reservations;

    public ReservationService(RoomRepository rooms, RoomReservationRepository reservations) {
        this.rooms = rooms;
        this.reservations = reservations;
    }

    @Transactional
    public ReservationResponse request(UUID requesterId, String role, ReservationRequest request) {
        if (!Roles.ETUDIANT.equals(role) && !Roles.ENSEIGNANT.equals(role) && !Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("RESERVATION_ROLE_REQUIRED",
                    "Un compte étudiant, enseignant ou administrateur est requis");
        }
        if (!request.endsAt().isAfter(request.startsAt()) || !request.startsAt().isAfter(Instant.now())) {
            throw ApiException.badRequest("INVALID_RESERVATION_TIME",
                    "La fin doit être après le début et la réservation doit commencer dans le futur");
        }

        var room = rooms.findByIdForReservation(request.roomId())
                .filter(candidate -> candidate.getStatus() == RoomStatus.AVAILABLE)
                .orElseThrow(() -> ApiException.notFound("ROOM_NOT_AVAILABLE", "Salle introuvable ou indisponible"));
        if (reservations.existsOverlapping(room.getId(), request.startsAt(), request.endsAt(), BLOCKING_STATUSES)) {
            throw ApiException.conflict("ROOM_ALREADY_BOOKED", "La salle est déjà réservée sur cette plage horaire");
        }

        RoomReservation reservation = reservations.save(new RoomReservation(room, requesterId,
                request.purpose().trim(), request.startsAt(), request.endsAt()));
        return ReservationResponse.from(reservation);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listMine(UUID requesterId) {
        return reservations.findAllByRequesterIdOrderByStartsAtDesc(requesterId).stream()
                .map(ReservationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Page<ReservationResponse> listAll(String role, int page, int size) {
        if (!Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Cette opération est réservée à l'administration");
        }
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE",
                    "La page doit être positive et la taille comprise entre 1 et 100");
        }
        return reservations.findAllByOrderByStartsAtDesc(
                        PageRequest.of(page, size, Sort.by("startsAt").descending()))
                .map(ReservationResponse::from);
    }

    @Transactional
    public ReservationResponse decide(UUID id, ReservationDecisionRequest request) {
        RoomReservation reservation = reservations.findById(id)
                .orElseThrow(() -> ApiException.notFound("RESERVATION_NOT_FOUND", "Réservation introuvable"));
        if (reservation.getStatus() != ReservationStatus.REQUESTED) {
            throw ApiException.conflict("RESERVATION_ALREADY_DECIDED", "Cette réservation a déjà été traitée");
        }
        reservation.decide(request.approved(), request.note() == null ? null : request.note().trim());
        return ReservationResponse.from(reservation);
    }

    @Transactional
    public void cancel(UUID id, UUID requesterId, String role) {
        RoomReservation reservation = reservations.findById(id)
                .orElseThrow(() -> ApiException.notFound("RESERVATION_NOT_FOUND", "Réservation introuvable"));
        if (!Roles.ADMIN.equals(role) && !reservation.getRequesterId().equals(requesterId)) {
            throw ApiException.forbidden("RESERVATION_ACCESS_DENIED", "Vous ne pouvez annuler que vos réservations");
        }
        if (reservation.getStatus() == ReservationStatus.CANCELLED
                || reservation.getStatus() == ReservationStatus.REJECTED) {
            throw ApiException.conflict("RESERVATION_NOT_ACTIVE", "Cette réservation ne peut plus être annulée");
        }
        reservation.cancel();
    }
}
