package ma.smartcampus.notification.repository;

import ma.smartcampus.notification.domain.NotificationRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationRecord, UUID> {

    Page<NotificationRecord> findAllByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    long countByUserIdAndReadAtIsNull(UUID userId);

    long countByUserId(UUID userId);

    long countByUserIdAndType(UUID userId, String type);

    Optional<NotificationRecord> findByIdAndUserId(UUID id, UUID userId);

    Optional<NotificationRecord> findBySourceEventId(UUID sourceEventId);
}
