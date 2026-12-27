package ma.smartcampus.teacher.repository;

import ma.smartcampus.teacher.domain.CourseEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseEnrollmentRepository extends JpaRepository<CourseEnrollment, UUID> {

    Optional<CourseEnrollment> findByCourse_IdAndStudentId(UUID courseId, UUID studentId);

    List<CourseEnrollment> findByCourse_IdOrderByCreatedAtAsc(UUID courseId);

    List<CourseEnrollment> findByStudentIdOrderByCreatedAtDesc(UUID studentId);

    boolean existsByCourse_IdAndStudentIdAndStatus(UUID courseId, UUID studentId,
                                                    ma.smartcampus.teacher.domain.EnrollmentStatus status);
}
