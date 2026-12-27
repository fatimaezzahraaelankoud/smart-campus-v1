package ma.smartcampus.auth.api;

import ma.smartcampus.auth.domain.UserAccount;

import java.util.UUID;

public record UserResponse(UUID id, String email, String fullName, String role) {

    public static UserResponse from(UserAccount user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole().claimValue());
    }
}
