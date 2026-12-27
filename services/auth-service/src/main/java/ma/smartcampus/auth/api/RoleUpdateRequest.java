package ma.smartcampus.auth.api;

import jakarta.validation.constraints.NotNull;
import ma.smartcampus.auth.domain.UserRole;

public record RoleUpdateRequest(@NotNull UserRole role) {
}
