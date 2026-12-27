package ma.smartcampus.room.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.room.service.BuildingService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/buildings")
public class BuildingController {

    private final BuildingService buildings;

    public BuildingController(BuildingService buildings) {
        this.buildings = buildings;
    }

    @GetMapping
    public List<BuildingResponse> list() {
        return buildings.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BuildingResponse create(@AuthenticationPrincipal Jwt jwt,
                                   @Valid @RequestBody BuildingRequest request) {
        requireAdmin(jwt);
        return buildings.create(request);
    }

    private static void requireAdmin(Jwt jwt) {
        if (jwt == null || !Roles.ADMIN.equals(jwt.getClaimAsString("role"))) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Cette opération est réservée à l'administration");
        }
    }
}
