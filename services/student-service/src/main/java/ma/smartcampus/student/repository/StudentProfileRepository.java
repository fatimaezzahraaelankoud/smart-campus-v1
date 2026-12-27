package ma.smartcampus.student.repository;

import ma.smartcampus.student.domain.StudentProfile;
import ma.smartcampus.student.domain.StudentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, UUID> {

    Optional<StudentProfile> findByEmail(String email);

    @Query("""
            select s from StudentProfile s
            where (:departmentId is null or s.department.id = :departmentId)
              and (:status is null or s.status = :status)
              and (lower(s.fullName) like lower(concat('%', :query, '%'))
                   or lower(s.email) like lower(concat('%', :query, '%')))
            """)
    Page<StudentProfile> search(@Param("departmentId") UUID departmentId,
                                @Param("status") StudentStatus status,
                                @Param("query") String query,
                                Pageable pageable);
}
