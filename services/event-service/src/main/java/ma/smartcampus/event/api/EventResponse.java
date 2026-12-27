package ma.smartcampus.event.api;

import ma.smartcampus.event.domain.CampusEvent;
import ma.smartcampus.event.domain.EventStatus;

import java.time.Instant;
import java.util.UUID;

public record EventResponse(
        UUID id,
        String title,
        String description,
        String location,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        EventStatus status,
        UUID createdBy) {

    public static EventResponse from(CampusEvent event) {
        return new EventResponse(event.getId(), event.getTitle(), event.getDescription(), event.getLocation(),
                event.getStartsAt(), event.getEndsAt(), event.getCapacity(), event.getStatus(), event.getCreatedBy());
    }
}
