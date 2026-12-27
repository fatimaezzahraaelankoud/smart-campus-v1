package ma.smartcampus.room.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "room_reservations")
public class RoomReservation {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private CampusRoom room;

    @Column(name = "requester_id", nullable = false)
    private UUID requesterId;

    @Column(nullable = false, length = 200)
    private String purpose;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RoomReservation() {
    }

    public RoomReservation(CampusRoom room, UUID requesterId, String purpose, Instant startsAt, Instant endsAt) {
        this.id = UUID.randomUUID();
        this.room = room;
        this.requesterId = requesterId;
        this.purpose = purpose;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.status = ReservationStatus.REQUESTED;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public CampusRoom getRoom() {
        return room;
    }

    public UUID getRequesterId() {
        return requesterId;
    }

    public String getPurpose() {
        return purpose;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public String getDecisionNote() {
        return decisionNote;
    }

    public void decide(boolean approved, String note) {
        status = approved ? ReservationStatus.APPROVED : ReservationStatus.REJECTED;
        decisionNote = note;
    }

    public void cancel() {
        status = ReservationStatus.CANCELLED;
    }
}
