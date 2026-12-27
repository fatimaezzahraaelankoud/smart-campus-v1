package ma.smartcampus.teacher.repository;

import ma.smartcampus.teacher.domain.CourseGrade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseGradeRepository extends JpaRepository<CourseGrade, UUID> {

    Optional<CourseGrade> findByCourse_IdAndStudentId(UUID courseId, UUID studentId);

    List<CourseGrade> findByStudentIdOrderByUpdatedAtDesc(UUID studentId);

    List<CourseGrade> findByCourse_IdOrderByUpdatedAtDesc(UUID courseId);
}
