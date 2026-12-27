package ma.smartcampus.teacher.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.teacher.service.CourseAnnouncementService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/courses/{courseId}/announcements")
public class CourseAnnouncementController {

    private final CourseAnnouncementService announcements;

    public CourseAnnouncementController(CourseAnnouncementService announcements) {
        this.announcements = announcements;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CourseAnnouncementResponse send(@AuthenticationPrincipal Jwt jwt,
                                            @PathVariable UUID courseId,
                                            @Valid @RequestBody CourseAnnouncementRequest request) {
        return announcements.send(principalId(jwt), jwt.getClaimAsString("role"), courseId, request);
    }

    private static UUID principalId(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.unauthorized("INVALID_TOKEN", "Identifiant utilisateur invalide");
        }
    }
}
