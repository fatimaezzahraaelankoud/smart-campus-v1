package ma.smartcampus.auth.api;

import jakarta.validation.Valid;
import ma.smartcampus.auth.service.AuthService;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/auth/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                authService.register(request.email(), request.fullName(), request.password()));
    }

    @PostMapping("/auth/login")
    public AuthTokens login(@Valid @RequestBody LoginRequest request) {
        return requireTokens(authService.login(request.email(), request.password()));
    }

    @PostMapping("/auth/refresh")
    public AuthTokens refresh(@Valid @RequestBody RefreshRequest request) {
        return requireTokens(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt,
                                       @Valid @RequestBody LogoutRequest request) {
        authService.logout(UUID.fromString(jwt.getSubject()), request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/password/change")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt,
                                                @Valid @RequestBody ChangePasswordRequest request) {
        boolean changed = authService.changePassword(UUID.fromString(jwt.getSubject()),
                request.currentPassword(), request.newPassword());
        if (!changed) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Mot de passe actuel incorrect");
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/auth/.well-known/jwks.json", produces = "application/json")
    public String jwks() {
        return jwtService.publicJwks();
    }

    private AuthTokens requireTokens(AuthService.TokenResult result) {
        if (!result.succeeded()) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Identifiants ou jeton invalides");
        }
        return result.tokens();
    }
}
