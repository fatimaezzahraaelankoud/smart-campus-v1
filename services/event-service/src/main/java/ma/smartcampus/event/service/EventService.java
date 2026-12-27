package ma.smartcampus.event.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.event.api.EventRequest;
import ma.smartcampus.event.api.EventResponse;
import ma.smartcampus.event.api.RegistrationResponse;
import ma.smartcampus.event.domain.CampusEvent;
import ma.smartcampus.event.domain.EventRegistration;
import ma.smartcampus.event.domain.EventStatus;
import ma.smartcampus.event.domain.RegistrationStatus;
import ma.smartcampus.event.repository.CampusEventRepository;
import ma.smartcampus.event.repository.EventRegistrationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class EventService {

    private final CampusEventRepository events;
    private final EventRegistrationRepository registrations;

    public EventService(CampusEventRepository events, EventRegistrationRepository registrations) {
        this.events = events;
        this.registrations = registrations;
    }

    @Transactional
    public EventResponse create(UUID creatorId, String role, EventRequest request) {
        if (!Roles.ENSEIGNANT.equals(role) && !Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("EVENT_CREATOR_REQUIRED", "Seuls les enseignants peuvent créer un événement");
        }
        validateTimes(request.startsAt(), request.endsAt());
        CampusEvent event = new CampusEvent(request.title().trim(), request.description().trim(),
                request.location().trim(), request.startsAt(), request.endsAt(), request.capacity(), creatorId);
        return EventResponse.from(events.save(event));
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> list(String role, int page, int size, String query) {
        validatePage(page, size);
        String normalizedQuery = query == null || query.isBlank() ? "" : query.trim();
        return events.search(Roles.ADMIN.equals(role), normalizedQuery,
                        PageRequest.of(page, size, Sort.by("startsAt").ascending()))
                .map(EventResponse::from);
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID id, UUID requesterId, String role) {
        CampusEvent event = events.findById(id)
                .orElseThrow(() -> ApiException.notFound("EVENT_NOT_FOUND", "Événement introuvable"));
        requireVisible(event, requesterId, role);
        return EventResponse.from(event);
    }

    @Transactional
    public EventResponse update(UUID id, UUID requesterId, String role, EventRequest request) {
        CampusEvent event = events.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("EVENT_NOT_FOUND", "Événement introuvable"));
        if (event.getStatus() != EventStatus.DRAFT) {
            throw ApiException.conflict("EVENT_NOT_EDITABLE", "Seuls les brouillons peuvent être modifiés");
        }
        if (!Roles.ADMIN.equals(role) && !event.getCreatedBy().equals(requesterId)) {
            throw ApiException.forbidden("EVENT_ACCESS_DENIED", "Vous ne pouvez modifier que vos événements");
        }
        validateTimes(request.startsAt(), request.endsAt());
        event.update(request.title().trim(), request.description().trim(), request.location().trim(),
                request.startsAt(), request.endsAt(), request.capacity());
        return EventResponse.from(event);
    }

    @Transactional
    public EventResponse publish(UUID id) {
        CampusEvent event = events.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("EVENT_NOT_FOUND", "Événement introuvable"));
        if (event.getStatus() != EventStatus.DRAFT) {
            throw ApiException.conflict("EVENT_NOT_DRAFT", "Seul un brouillon peut être publié");
        }
        event.publish();
        return EventResponse.from(event);
    }

    @Transactional
    public RegistrationResponse register(UUID eventId, UUID userId, String role) {
        requireEventParticipant(role);
        CampusEvent event = events.findByIdForUpdate(eventId)
                .orElseThrow(() -> ApiException.notFound("EVENT_NOT_FOUND", "Événement introuvable"));
        if (event.getStatus() != EventStatus.PUBLISHED || !event.getStartsAt().isAfter(Instant.now())) {
            throw ApiException.conflict("EVENT_NOT_OPEN", "Les inscriptions à cet événement sont fermées");
        }

        EventRegistration existing = registrations.findByEvent_IdAndUserId(eventId, userId).orElse(null);
        if (existing != null && existing.getStatus() != RegistrationStatus.CANCELLED) {
            throw ApiException.conflict("ALREADY_REGISTERED", "Vous êtes déjà inscrit à cet événement");
        }

        long confirmed = registrations.countByEvent_IdAndStatus(eventId, RegistrationStatus.CONFIRMED);
        RegistrationStatus status = confirmed < event.getCapacity()
                ? RegistrationStatus.CONFIRMED : RegistrationStatus.WAITLISTED;
        if (existing == null) {
            existing = new EventRegistration(event, userId, status);
        } else {
            existing.reRegister(status);
        }
        return RegistrationResponse.from(registrations.save(existing));
    }

    @Transactional(readOnly = true)
    public RegistrationResponse registration(UUID eventId, UUID userId) {
        return registrations.findActive(eventId, userId, RegistrationStatus.CANCELLED)
                .map(RegistrationResponse::from)
                .orElseThrow(() -> ApiException.notFound("REGISTRATION_NOT_FOUND", "Inscription introuvable"));
    }

    @Transactional
    public void cancelRegistration(UUID eventId, UUID userId, String role) {
        requireEventParticipant(role);
        CampusEvent event = events.findByIdForUpdate(eventId)
                .orElseThrow(() -> ApiException.notFound("EVENT_NOT_FOUND", "Événement introuvable"));
        EventRegistration registration = registrations.findActive(eventId, userId, RegistrationStatus.CANCELLED)
                .orElseThrow(() -> ApiException.notFound("REGISTRATION_NOT_FOUND", "Inscription introuvable"));
        boolean wasConfirmed = registration.getStatus() == RegistrationStatus.CONFIRMED;
        registration.cancel();
        if (wasConfirmed) {
            registrations.findFirstByEvent_IdAndStatusOrderByCreatedAtAsc(eventId, RegistrationStatus.WAITLISTED)
                    .ifPresent(EventRegistration::promote);
        }
    }

    private static void requireVisible(CampusEvent event, UUID requesterId, String role) {
        if (event.getStatus() != EventStatus.PUBLISHED
                && !Roles.ADMIN.equals(role) && !event.getCreatedBy().equals(requesterId)) {
            throw ApiException.notFound("EVENT_NOT_FOUND", "Événement introuvable");
        }
    }

    private static void requireEventParticipant(String role) {
        if (!Roles.ETUDIANT.equals(role) && !Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("EVENT_PARTICIPANT_REQUIRED",
                    "L'inscription aux événements est réservée aux étudiants");
        }
    }

    private static void validateTimes(Instant startsAt, Instant endsAt) {
        if (!endsAt.isAfter(startsAt) || !startsAt.isAfter(Instant.now())) {
            throw ApiException.badRequest("INVALID_EVENT_TIME", "L'événement doit commencer dans le futur et finir après son début");
        }
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "La page doit être positive et la taille comprise entre 1 et 100");
        }
    }
}
