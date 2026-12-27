package ma.smartcampus.teacher.api;

import java.util.UUID;

public record CourseAnnouncementResponse(UUID eventId, int recipientCount) {
}
