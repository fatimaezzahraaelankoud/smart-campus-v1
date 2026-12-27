package ma.smartcampus.teacher.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.teacher.service.AcademicService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/grades")
public class GradeController {

    private final AcademicService academics;

    public GradeController(AcademicService academics) {
        this.academics = academics;
    }

    @GetMapping("/me")
    public List<GradeResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return academics.myGrades(principalId(jwt), role(jwt));
    }

    @GetMapping
    public List<GradeResponse> forCourse(@AuthenticationPrincipal Jwt jwt,
                                         @RequestParam UUID courseId) {
        return academics.courseGrades(principalId(jwt), role(jwt), courseId);
    }

    @PutMapping
    public GradeResponse save(@AuthenticationPrincipal Jwt jwt,
                              @Valid @RequestBody GradeRequest request) {
        return academics.saveGrade(principalId(jwt), role(jwt), request);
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
