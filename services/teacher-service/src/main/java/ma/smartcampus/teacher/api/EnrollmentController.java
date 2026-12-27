package ma.smartcampus.teacher.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.teacher.service.AcademicService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/enrollments")
public class EnrollmentController {

    private final AcademicService academics;

    public EnrollmentController(AcademicService academics) {
        this.academics = academics;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EnrollmentResponse request(@AuthenticationPrincipal Jwt jwt,
                                      @Valid @RequestBody EnrollmentRequest request) {
        return academics.requestEnrollment(principalId(jwt), role(jwt), request.courseId());
    }

    @GetMapping("/me")
    public List<EnrollmentResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return academics.myEnrollments(principalId(jwt), role(jwt));
    }

    @GetMapping
    public List<EnrollmentResponse> forCourse(@AuthenticationPrincipal Jwt jwt,
                                              @RequestParam UUID courseId) {
        return academics.courseEnrollments(principalId(jwt), role(jwt), courseId);
    }

    @PatchMapping("/{id}")
    public EnrollmentResponse decide(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                      @RequestBody EnrollmentDecisionRequest request) {
        return academics.decideEnrollment(principalId(jwt), role(jwt), id, request.approved());
    }

    private static UUID principalId(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.unauthorized("INVALID_TOKEN", "Identifiant utilisateur invalide");
        }
    }

    private static String role(Jwt jwt) {
        return jwt.getClaimAsString("role");
    }
}
