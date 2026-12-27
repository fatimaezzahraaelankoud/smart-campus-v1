package ma.smartcampus.teacher.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.teacher.api.EnrollmentResponse;
import ma.smartcampus.teacher.api.GradeRequest;
import ma.smartcampus.teacher.api.GradeResponse;
import ma.smartcampus.teacher.domain.Course;
import ma.smartcampus.teacher.domain.CourseEnrollment;
import ma.smartcampus.teacher.domain.CourseGrade;
import ma.smartcampus.teacher.domain.EnrollmentStatus;
import ma.smartcampus.teacher.repository.CourseEnrollmentRepository;
import ma.smartcampus.teacher.repository.CourseGradeRepository;
import ma.smartcampus.teacher.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AcademicService {

    private final CourseRepository courses;
    private final CourseEnrollmentRepository enrollments;
    private final CourseGradeRepository grades;

    public AcademicService(CourseRepository courses, CourseEnrollmentRepository enrollments,
                           CourseGradeRepository grades) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.grades = grades;
    }

    @Transactional
    public EnrollmentResponse requestEnrollment(UUID studentId, String role, UUID courseId) {
        if (!Roles.ETUDIANT.equals(role)) {
            throw ApiException.forbidden("STUDENT_ENROLLMENT_REQUIRED",
                    "Seuls les étudiants peuvent demander une inscription");
        }
        Course course = getCourse(courseId);
        if (enrollments.findByCourse_IdAndStudentId(courseId, studentId).isPresent()) {
            throw ApiException.conflict("ENROLLMENT_EXISTS", "Une demande existe déjà pour ce cours");
        }
        return EnrollmentResponse.from(enrollments.save(new CourseEnrollment(course, studentId)));
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> myEnrollments(UUID studentId, String role) {
        if (!Roles.ETUDIANT.equals(role)) {
            throw ApiException.forbidden("STUDENT_ACCESS_DENIED", "Cette liste est réservée aux étudiants");
        }
        return enrollments.findByStudentIdOrderByCreatedAtDesc(studentId).stream()
                .map(EnrollmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<EnrollmentResponse> courseEnrollments(UUID requesterId, String role, UUID courseId) {
        requireCourseOwner(requesterId, role, courseId);
        return enrollments.findByCourse_IdOrderByCreatedAtAsc(courseId).stream()
                .map(EnrollmentResponse::from).toList();
    }

    @Transactional
    public EnrollmentResponse decideEnrollment(UUID requesterId, String role, UUID enrollmentId,
                                               boolean approved) {
        CourseEnrollment enrollment = enrollments.findById(enrollmentId)
                .orElseThrow(() -> ApiException.notFound("ENROLLMENT_NOT_FOUND", "Demande d'inscription introuvable"));
        requireCourseOwner(requesterId, role, enrollment.getCourse().getId());
        if (enrollment.getStatus() != EnrollmentStatus.REQUESTED) {
            throw ApiException.conflict("ENROLLMENT_ALREADY_DECIDED", "Cette demande a déjà été traitée");
        }
        enrollment.decide(approved);
        return EnrollmentResponse.from(enrollment);
    }

    @Transactional
    public GradeResponse saveGrade(UUID requesterId, String role, GradeRequest request) {
        Course course = requireCourseOwner(requesterId, role, request.courseId());
        if (!enrollments.existsByCourse_IdAndStudentIdAndStatus(
                request.courseId(), request.studentId(), EnrollmentStatus.ENROLLED)) {
            throw ApiException.conflict("STUDENT_NOT_ENROLLED",
                    "Une note ne peut être attribuée qu'à un étudiant inscrit");
        }
        CourseGrade grade = grades.findByCourse_IdAndStudentId(request.courseId(), request.studentId())
                .map(existing -> {
                    existing.update(request.score(), normalizeFeedback(request.feedback()));
                    return existing;
                })
                .orElseGet(() -> new CourseGrade(course, request.studentId(), request.score(),
                        normalizeFeedback(request.feedback())));
        return GradeResponse.from(grades.save(grade));
    }

    @Transactional(readOnly = true)
    public List<GradeResponse> myGrades(UUID studentId, String role) {
        if (!Roles.ETUDIANT.equals(role)) {
            throw ApiException.forbidden("STUDENT_ACCESS_DENIED", "Cette liste est réservée aux étudiants");
        }
        return grades.findByStudentIdOrderByUpdatedAtDesc(studentId).stream()
                .map(GradeResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<GradeResponse> courseGrades(UUID requesterId, String role, UUID courseId) {
        requireCourseOwner(requesterId, role, courseId);
        return grades.findByCourse_IdOrderByUpdatedAtDesc(courseId).stream()
                .map(GradeResponse::from).toList();
    }

    private Course requireCourseOwner(UUID requesterId, String role, UUID courseId) {
        Course course = getCourse(courseId);
        if (!Roles.ADMIN.equals(role) && !course.getTeacherId().equals(requesterId)) {
            throw ApiException.forbidden("COURSE_ACCESS_DENIED", "Vous ne gérez pas ce cours");
        }
        if (!Roles.ADMIN.equals(role) && !Roles.ENSEIGNANT.equals(role)) {
            throw ApiException.forbidden("COURSE_MANAGER_REQUIRED",
                    "Cette opération est réservée aux enseignants et à l'administration");
        }
        return course;
    }

    private Course getCourse(UUID courseId) {
        return courses.findById(courseId)
                .orElseThrow(() -> ApiException.notFound("COURSE_NOT_FOUND", "Cours introuvable"));
    }

    private static String normalizeFeedback(String feedback) {
        return feedback == null || feedback.isBlank() ? null : feedback.trim();
    }
}
