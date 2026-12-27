package ma.smartcampus.room.api;

import jakarta.validation.Valid;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.room.service.RoomService;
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
@RequestMapping("/api/v1/rooms")
public class RoomController {

    private final RoomService rooms;

    public RoomController(RoomService rooms) {
        this.rooms = rooms;
    }

    @GetMapping
    public List<RoomResponse> list() {
        return rooms.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoomResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RoomRequest request) {
        if (jwt == null || !Roles.ADMIN.equals(jwt.getClaimAsString("role"))) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Cette opération est réservée à l'administration");
        }
        return rooms.create(request);
    }
}
