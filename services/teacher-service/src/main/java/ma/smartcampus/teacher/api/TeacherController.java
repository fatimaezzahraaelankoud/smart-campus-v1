package ma.smartcampus.teacher.api;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.teacher.service.TeacherService;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teachers")
public class TeacherController {

    private final TeacherService teachers;

    public TeacherController(TeacherService teachers) {
        this.teachers = teachers;
    }

    @GetMapping("/me")
    public TeacherResponse me(@AuthenticationPrincipal Jwt jwt) {
        return teachers.getCurrent(principalId(jwt), jwt.getClaimAsString("role"));
    }

    @GetMapping
    public Page<TeacherResponse> list(@RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      @RequestParam(required = false) String q) {
        return teachers.list(page, size, q);
    }

    private static UUID principalId(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.unauthorized("INVALID_TOKEN", "Identifiant utilisateur invalide");
        }
    }
}
