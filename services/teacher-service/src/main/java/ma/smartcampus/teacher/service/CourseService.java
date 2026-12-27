package ma.smartcampus.teacher.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.teacher.api.CourseRequest;
import ma.smartcampus.teacher.api.CourseResponse;
import ma.smartcampus.teacher.api.CourseSessionRequest;
import ma.smartcampus.teacher.api.CourseSessionResponse;
import ma.smartcampus.teacher.domain.Course;
import ma.smartcampus.teacher.domain.CourseSession;
import ma.smartcampus.teacher.repository.CourseRepository;
import ma.smartcampus.teacher.repository.CourseSessionRepository;
import ma.smartcampus.teacher.repository.TeacherProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CourseService {

    private final CourseRepository courses;
    private final CourseSessionRepository sessions;
    private final TeacherProfileRepository teachers;

    public CourseService(CourseRepository courses, CourseSessionRepository sessions,
                         TeacherProfileRepository teachers) {
        this.courses = courses;
        this.sessions = sessions;
        this.teachers = teachers;
    }

    @Transactional
    public CourseResponse createCourse(UUID requesterId, String role, CourseRequest request) {
        requireCourseManager(role);
        String code = request.code().trim().toUpperCase();
        if (courses.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("COURSE_CODE_EXISTS", "Ce code de cours est déjà utilisé");
        }
        UUID teacherId = requesterId;
        if (Roles.ADMIN.equals(role)) {
            teacherId = request.teacherId();
            if (teacherId == null || teachers.findById(teacherId)
                    .filter(teacher -> teacher.isActive()).isEmpty()) {
                throw ApiException.badRequest("INVALID_COURSE_TEACHER",
                        "Un enseignant actif doit être attribué au cours");
            }
        } else if (request.teacherId() != null && !request.teacherId().equals(requesterId)) {
            throw ApiException.forbidden("COURSE_ACCESS_DENIED",
                    "Un enseignant ne peut pas attribuer un cours à un autre compte");
        }
        Course course = new Course(code, request.title().trim(), request.description().trim(),
                request.departmentCode().trim().toUpperCase(), request.studyYear(), teacherId, requesterId);
        return CourseResponse.from(courses.save(course));
    }

    @Transactional(readOnly = true)
    public Page<CourseResponse> listCourses(UUID requesterId, String role, int page, int size, boolean mine) {
        validatePage(page, size);
        if (mine && !Roles.ENSEIGNANT.equals(role) && !Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("TEACHER_ACCESS_DENIED", "Cette liste est réservée aux enseignants");
        }
        Page<Course> result = mine && !Roles.ADMIN.equals(role)
                ? courses.findByTeacherIdOrderByCodeAsc(requesterId, PageRequest.of(page, size))
                : courses.findAllByOrderByCodeAsc(PageRequest.of(page, size));
        return result.map(CourseResponse::from);
    }

    @Transactional
    public CourseSessionResponse createSession(UUID requesterId, String role, CourseSessionRequest request) {
        requireCourseManager(role);
        if (!request.endsAt().isAfter(request.startsAt())) {
            throw ApiException.badRequest("INVALID_SESSION_TIME", "La fin doit être postérieure au début");
        }
        Course course = courses.findById(request.courseId())
                .orElseThrow(() -> ApiException.notFound("COURSE_NOT_FOUND", "Cours introuvable"));
        if (!Roles.ADMIN.equals(role) && !course.getTeacherId().equals(requesterId)) {
            throw ApiException.forbidden("COURSE_ACCESS_DENIED", "Vous ne pouvez planifier que vos propres cours");
        }
        if (sessions.countTeacherConflicts(course.getTeacherId(), request.startsAt(), request.endsAt()) > 0) {
            throw ApiException.conflict("TEACHER_ALREADY_SCHEDULED",
                    "L'enseignant a déjà une séance sur cette plage horaire");
        }
        if (request.roomId() != null
                && sessions.countRoomConflicts(request.roomId(), request.startsAt(), request.endsAt()) > 0) {
            throw ApiException.conflict("ROOM_ALREADY_SCHEDULED",
                    "La salle est déjà utilisée sur cette plage horaire");
        }
        return CourseSessionResponse.from(sessions.save(
                new CourseSession(course, request.roomId(), request.startsAt(), request.endsAt())));
    }

    @Transactional(readOnly = true)
    public List<CourseSessionResponse> listSessions(Instant from, Instant to) {
        if (from != null && to != null && !to.isAfter(from)) {
            throw ApiException.badRequest("INVALID_TIME_RANGE", "La date de fin doit être postérieure à la date de début");
        }
        List<CourseSession> result;
        if (from == null) {
            result = to == null ? sessions.findAllOrdered() : sessions.findStartingBefore(to);
        } else {
            result = to == null ? sessions.findStartingAtOrAfter(from) : sessions.findInRange(from, to);
        }
        return result.stream().map(CourseSessionResponse::from).toList();
    }

    private static void requireCourseManager(String role) {
        if (!Roles.ENSEIGNANT.equals(role) && !Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("COURSE_MANAGER_REQUIRED",
                    "La gestion des cours est réservée aux enseignants et à l'administration");
        }
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE",
                    "La page doit être positive et la taille comprise entre 1 et 100");
        }
    }
}
