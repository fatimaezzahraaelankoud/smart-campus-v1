package ma.smartcampus.teacher.repository;

import ma.smartcampus.teacher.domain.Course;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CourseRepository extends JpaRepository<Course, UUID> {

    Page<Course> findAllByOrderByCodeAsc(Pageable pageable);

    Page<Course> findByTeacherIdOrderByCodeAsc(UUID teacherId, Pageable pageable);

    boolean existsByCodeIgnoreCase(String code);
}
