package ma.smartcampus.teacher.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.teacher.service.CourseService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courses;

    public CourseController(CourseService courses) {
        this.courses = courses;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseResponse create(@AuthenticationPrincipal Jwt jwt,
                                 @Valid @RequestBody CourseRequest request) {
        return courses.createCourse(principalId(jwt), role(jwt), request);
    }

    @GetMapping
    public Page<CourseResponse> list(@AuthenticationPrincipal Jwt jwt,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "100") int size,
                                     @RequestParam(defaultValue = "false") boolean mine) {
        return courses.listCourses(principalId(jwt), role(jwt), page, size, mine);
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
