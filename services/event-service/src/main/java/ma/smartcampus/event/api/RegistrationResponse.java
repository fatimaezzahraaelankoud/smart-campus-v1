package ma.smartcampus.event.api;

import ma.smartcampus.event.domain.EventRegistration;
import ma.smartcampus.event.domain.RegistrationStatus;

import java.util.UUID;

public record RegistrationResponse(UUID registrationId, UUID eventId, UUID userId, RegistrationStatus status) {

    public static RegistrationResponse from(EventRegistration registration) {
        return new RegistrationResponse(registration.getId(), registration.getEvent().getId(),
                registration.getUserId(), registration.getStatus());
    }
}
