package ma.smartcampus.auth.api;

import jakarta.validation.Valid;
import ma.smartcampus.auth.service.AuthService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users/admin")
public class AdminUserController {

    private final AuthService authService;

    public AdminUserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public Page<UserResponse> list(@AuthenticationPrincipal Jwt jwt,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return authService.listUsers(role(jwt), page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@AuthenticationPrincipal Jwt jwt,
                               @Valid @RequestBody ManagedUserRequest request) {
        return authService.createManagedUser(request.email(), request.fullName(), request.password(),
                request.role(), role(jwt));
    }

    @PutMapping("/{id}/role")
    public UserResponse changeRole(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                   @Valid @RequestBody RoleUpdateRequest request) {
        return authService.changeUserRole(id, request.role(), role(jwt));
    }

    private static String role(Jwt jwt) {
        return jwt == null ? null : jwt.getClaimAsString("role");
    }
}
