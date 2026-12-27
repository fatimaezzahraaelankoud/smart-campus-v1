package ma.smartcampus.room.repository;

import ma.smartcampus.room.domain.RoomReservation;
import ma.smartcampus.room.domain.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomReservationRepository extends JpaRepository<RoomReservation, UUID> {

    @Query("""
            select case when count(r) > 0 then true else false end
            from RoomReservation r
            where r.room.id = :roomId
              and r.status in :activeStatuses
              and r.startsAt < :endsAt
              and r.endsAt > :startsAt
            """)
    boolean existsOverlapping(@Param("roomId") UUID roomId,
                              @Param("startsAt") Instant startsAt,
                              @Param("endsAt") Instant endsAt,
                              @Param("activeStatuses") List<ReservationStatus> activeStatuses);

    List<RoomReservation> findAllByRequesterIdOrderByStartsAtDesc(UUID requesterId);

    Page<RoomReservation> findAllByOrderByStartsAtDesc(Pageable pageable);

    Optional<RoomReservation> findByIdAndRequesterId(UUID id, UUID requesterId);
}
