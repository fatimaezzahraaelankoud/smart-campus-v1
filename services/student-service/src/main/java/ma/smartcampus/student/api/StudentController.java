package ma.smartcampus.student.api;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.student.domain.StudentStatus;
import ma.smartcampus.student.service.StudentService;
import org.springframework.data.domain.Page;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/students")
public class StudentController {

    private final StudentService students;

    public StudentController(StudentService students) {
        this.students = students;
    }

    @GetMapping("/me")
    public StudentResponse me(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = principalId(jwt);
        return students.get(userId, userId, role(jwt));
    }

    @GetMapping("/{id}")
    public StudentResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return students.get(id, principalId(jwt), role(jwt));
    }

    @GetMapping
    public Page<StudentResponse> list(@AuthenticationPrincipal Jwt jwt,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      @RequestParam(required = false) UUID departmentId,
                                      @RequestParam(required = false) StudentStatus status,
                                      @RequestParam(required = false) String q) {
        requireAdmin(jwt);
        return students.list(page, size, departmentId, status, q);
    }

    @PutMapping("/{id}")
    public StudentResponse update(@PathVariable UUID id,
                                  @AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody StudentUpdateRequest request) {
        requireAdmin(jwt);
        return students.update(id, request);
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

    private static void requireAdmin(Jwt jwt) {
        if (!Roles.ADMIN.equals(role(jwt))) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Cette opération est réservée à l'administration");
        }
    }
}
