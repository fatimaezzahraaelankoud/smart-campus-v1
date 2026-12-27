package ma.smartcampus.teacher.repository;

import ma.smartcampus.teacher.domain.CourseSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CourseSessionRepository extends JpaRepository<CourseSession, UUID> {

    @Query("select s from CourseSession s join fetch s.course order by s.startsAt")
    List<CourseSession> findAllOrdered();

    @Query("""
            select s from CourseSession s
            join fetch s.course
            where s.startsAt >= :fromTime
            order by s.startsAt
            """)
    List<CourseSession> findStartingAtOrAfter(@Param("fromTime") Instant fromTime);

    @Query("""
            select s from CourseSession s
            join fetch s.course
            where s.startsAt < :toTime
            order by s.startsAt
            """)
    List<CourseSession> findStartingBefore(@Param("toTime") Instant toTime);

    @Query("""
            select s from CourseSession s
            join fetch s.course
            where s.startsAt >= :fromTime
              and s.startsAt < :toTime
            order by s.startsAt
            """)
    List<CourseSession> findInRange(@Param("fromTime") Instant fromTime,
                                    @Param("toTime") Instant toTime);

    @Query("""
            select count(s) from CourseSession s
            where s.teacherId = :teacherId
              and s.startsAt < :endsAt and s.endsAt > :startsAt
            """)
    long countTeacherConflicts(@Param("teacherId") UUID teacherId,
                              @Param("startsAt") Instant startsAt,
                              @Param("endsAt") Instant endsAt);

    @Query("""
            select count(s) from CourseSession s
            where s.roomId = :roomId
              and s.startsAt < :endsAt and s.endsAt > :startsAt
            """)
    long countRoomConflicts(@Param("roomId") UUID roomId,
                            @Param("startsAt") Instant startsAt,
                            @Param("endsAt") Instant endsAt);
}
