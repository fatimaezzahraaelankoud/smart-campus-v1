package ma.smartcampus.event.repository;

import ma.smartcampus.event.domain.EventRegistration;
import ma.smartcampus.event.domain.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface EventRegistrationRepository extends JpaRepository<EventRegistration, UUID> {

    long countByEvent_IdAndStatus(UUID eventId, RegistrationStatus status);

    Optional<EventRegistration> findByEvent_IdAndUserId(UUID eventId, UUID userId);

    Optional<EventRegistration> findFirstByEvent_IdAndStatusOrderByCreatedAtAsc(
            UUID eventId, RegistrationStatus status);

    @Query("""
            select r from EventRegistration r
            where r.event.id = :eventId and r.userId = :userId and r.status <> :cancelled
            """)
    Optional<EventRegistration> findActive(@Param("eventId") UUID eventId,
                                           @Param("userId") UUID userId,
                                           @Param("cancelled") RegistrationStatus cancelled);
}
