package ma.smartcampus.teacher.repository;

import ma.smartcampus.teacher.domain.TeacherProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface TeacherProfileRepository extends JpaRepository<TeacherProfile, UUID> {

    @Query("""
            select t from TeacherProfile t
            where lower(t.fullName) like lower(concat('%', :query, '%'))
                 or lower(t.email) like lower(concat('%', :query, '%'))
            """)
    Page<TeacherProfile> search(@Param("query") String query, Pageable pageable);
}
