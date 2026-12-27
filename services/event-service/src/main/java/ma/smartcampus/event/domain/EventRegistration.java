package ma.smartcampus.event.domain;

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
@Table(name = "event_registrations")
public class EventRegistration {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private CampusEvent event;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RegistrationStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected EventRegistration() {
    }

    public EventRegistration(CampusEvent event, UUID userId, RegistrationStatus status) {
        this.id = UUID.randomUUID();
        this.event = event;
        this.userId = userId;
        this.status = status;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public CampusEvent getEvent() {
        return event;
    }

    public UUID getUserId() {
        return userId;
    }

    public RegistrationStatus getStatus() {
        return status;
    }

    public void promote() {
        status = RegistrationStatus.CONFIRMED;
        updatedAt = Instant.now();
    }

    public void reRegister(RegistrationStatus newStatus) {
        status = newStatus;
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    public void cancel() {
        status = RegistrationStatus.CANCELLED;
        updatedAt = Instant.now();
    }
}
