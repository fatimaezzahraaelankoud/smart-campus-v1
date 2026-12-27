package ma.smartcampus.student.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.student.service.DepartmentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/departments")
public class DepartmentController {

    private final DepartmentService departments;

    public DepartmentController(DepartmentService departments) {
        this.departments = departments;
    }

    @GetMapping
    public List<DepartmentResponse> list() {
        return departments.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentResponse create(@AuthenticationPrincipal Jwt jwt,
                                     @Valid @RequestBody DepartmentRequest request) {
        requireAdmin(jwt);
        return departments.create(request);
    }

    @PutMapping("/{id}")
    public DepartmentResponse update(@AuthenticationPrincipal Jwt jwt,
                                     @PathVariable UUID id,
                                     @Valid @RequestBody DepartmentRequest request) {
        requireAdmin(jwt);
        return departments.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        requireAdmin(jwt);
        departments.delete(id);
    }

    private static void requireAdmin(Jwt jwt) {
        if (jwt == null || !Roles.ADMIN.equals(jwt.getClaimAsString("role"))) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Cette opération est réservée à l'administration");
        }
    }
}
