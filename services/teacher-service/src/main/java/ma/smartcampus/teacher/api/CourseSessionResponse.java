package ma.smartcampus.teacher.api;

import ma.smartcampus.teacher.domain.CourseSession;

import java.time.Instant;
import java.util.UUID;

public record CourseSessionResponse(UUID id, UUID courseId, String courseCode, String courseTitle,
                                    String departmentCode, int studyYear, UUID teacherId,
                                    UUID roomId, Instant startsAt, Instant endsAt) {

    public static CourseSessionResponse from(CourseSession session) {
        return new CourseSessionResponse(session.getId(), session.getCourse().getId(),
                session.getCourse().getCode(), session.getCourse().getTitle(),
                session.getCourse().getDepartmentCode(), session.getCourse().getStudyYear(),
                session.getTeacherId(), session.getRoomId(), session.getStartsAt(), session.getEndsAt());
    }
}
