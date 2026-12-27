package ma.smartcampus.teacher.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.event.EventEnvelope;
import ma.smartcampus.common.event.Topics;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.teacher.api.CourseAnnouncementRequest;
import ma.smartcampus.teacher.api.CourseAnnouncementResponse;
import ma.smartcampus.teacher.domain.Course;
import ma.smartcampus.teacher.domain.EnrollmentStatus;
import ma.smartcampus.teacher.repository.CourseEnrollmentRepository;
import ma.smartcampus.teacher.repository.CourseRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class CourseAnnouncementService {

    private final CourseRepository courses;
    private final CourseEnrollmentRepository enrollments;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final boolean kafkaEnabled;

    public CourseAnnouncementService(CourseRepository courses, CourseEnrollmentRepository enrollments,
                                    KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper,
                                    @Value("${campus.kafka.enabled:false}") boolean kafkaEnabled) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.kafkaEnabled = kafkaEnabled;
    }

    @Transactional(readOnly = true)
    public CourseAnnouncementResponse send(UUID requesterId, String role, UUID courseId,
                                           CourseAnnouncementRequest request) {
        if (!Roles.ENSEIGNANT.equals(role) && !Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("COURSE_MANAGER_REQUIRED",
                    "Seuls les enseignants et l'administration peuvent envoyer une annonce");
        }
        Course course = courses.findById(courseId)
                .orElseThrow(() -> ApiException.notFound("COURSE_NOT_FOUND", "Cours introuvable"));
        if (!Roles.ADMIN.equals(role) && !course.getTeacherId().equals(requesterId)) {
            throw ApiException.forbidden("COURSE_ACCESS_DENIED", "Vous ne gérez pas ce cours");
        }
        if (!kafkaEnabled) {
            throw ApiException.unavailable("NOTIFICATION_DELIVERY_DISABLED",
                    "La diffusion Kafka n'est pas activée sur ce service");
        }
        List<UUID> recipientIds = enrollments.findByCourse_IdOrderByCreatedAtAsc(courseId).stream()
                .filter(enrollment -> enrollment.getStatus() == EnrollmentStatus.ENROLLED)
                .map(enrollment -> enrollment.getStudentId())
                .distinct()
                .toList();
        if (recipientIds.isEmpty()) {
            throw ApiException.conflict("COURSE_HAS_NO_ENROLLED_STUDENTS",
                    "Aucun étudiant inscrit ne peut recevoir cette annonce");
        }
        EventEnvelope<AnnouncementPayload> envelope = EventEnvelope.of(Topics.COURSE_ANNOUNCEMENT,
                "teacher-service", null, new AnnouncementPayload(courseId, request.title().trim(),
                        request.message().trim(), recipientIds));
        UUID eventId = envelope.eventId();
        String payload;
        try {
            payload = objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Impossible de sérialiser l'annonce de cours", e);
        }
        try {
            kafkaTemplate.send(Topics.COURSE_ANNOUNCEMENT, eventId.toString(), payload)
                    .get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.unavailable("NOTIFICATION_DELIVERY_FAILED", "Diffusion de l'annonce interrompue");
        } catch (ExecutionException | TimeoutException e) {
            throw ApiException.unavailable("NOTIFICATION_DELIVERY_FAILED", "La diffusion de l'annonce a échoué");
        }
        return new CourseAnnouncementResponse(eventId, recipientIds.size());
    }

    private record AnnouncementPayload(UUID courseId, String title, String message, List<UUID> recipientIds) {
    }
}
