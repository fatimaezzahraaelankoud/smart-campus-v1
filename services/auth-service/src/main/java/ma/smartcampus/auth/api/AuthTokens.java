package ma.smartcampus.auth.api;

public record AuthTokens(String accessToken, String refreshToken, String tokenType, long expiresIn) {
}
