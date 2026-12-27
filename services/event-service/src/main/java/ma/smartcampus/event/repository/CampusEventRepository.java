package ma.smartcampus.event.repository;

import jakarta.persistence.LockModeType;
import ma.smartcampus.event.domain.CampusEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CampusEventRepository extends JpaRepository<CampusEvent, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CampusEvent e where e.id = :id")
    Optional<CampusEvent> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            select e from CampusEvent e
            where (:includeDrafts = true or e.status = ma.smartcampus.event.domain.EventStatus.PUBLISHED)
              and (lower(e.title) like lower(concat('%', :query, '%'))
                   or lower(e.location) like lower(concat('%', :query, '%')))
            """)
    Page<CampusEvent> search(@Param("includeDrafts") boolean includeDrafts,
                             @Param("query") String query,
                             Pageable pageable);
}
