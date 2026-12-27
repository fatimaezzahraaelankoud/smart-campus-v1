package ma.smartcampus.room.repository;

import jakarta.persistence.LockModeType;
import ma.smartcampus.room.domain.CampusRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomRepository extends JpaRepository<CampusRoom, UUID> {

    List<CampusRoom> findAllByOrderByBuilding_NameAscCodeAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from CampusRoom r where r.id = :id")
    Optional<CampusRoom> findByIdForReservation(@Param("id") UUID id);
}
