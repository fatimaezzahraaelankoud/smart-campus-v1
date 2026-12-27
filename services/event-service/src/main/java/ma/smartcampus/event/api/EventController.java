package ma.smartcampus.event.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.event.service.EventService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService events;

    public EventController(EventService events) {
        this.events = events;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody EventRequest request) {
        return events.create(principalId(jwt), role(jwt), request);
    }

    @GetMapping
    public Page<EventResponse> list(@AuthenticationPrincipal Jwt jwt,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size,
                                    @RequestParam(required = false) String q) {
        return events.list(role(jwt), page, size, q);
    }

    @GetMapping("/{id}")
    public EventResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return events.get(id, principalId(jwt), role(jwt));
    }

    @PutMapping("/{id}")
    public EventResponse update(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                @Valid @RequestBody EventRequest request) {
        return events.update(id, principalId(jwt), role(jwt), request);
    }

    @PostMapping("/{id}/publish")
    public EventResponse publish(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        if (!Roles.ADMIN.equals(role(jwt))) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "La publication est réservée à l'administration");
        }
        return events.publish(id);
    }

    @PostMapping("/{id}/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return events.register(id, principalId(jwt), role(jwt));
    }

    @GetMapping("/{id}/registrations/me")
    public RegistrationResponse registration(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return events.registration(id, principalId(jwt));
    }

    @DeleteMapping("/{id}/registrations/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelRegistration(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        events.cancelRegistration(id, principalId(jwt), role(jwt));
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
