package ma.smartcampus.auth.service;

import ma.smartcampus.auth.api.AuthTokens;
import ma.smartcampus.auth.api.UserResponse;
import ma.smartcampus.auth.domain.RefreshToken;
import ma.smartcampus.auth.domain.UserAccount;
import ma.smartcampus.auth.domain.UserRole;
import ma.smartcampus.auth.repository.RefreshTokenRepository;
import ma.smartcampus.auth.repository.UserAccountRepository;
import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.JwtService;
import ma.smartcampus.common.security.Roles;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private static final int MAX_FAILED_LOGINS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserAccountRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final OutboxService outboxService;
    private final Duration refreshTokenTtl;
    private final Duration accessTokenTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserAccountRepository users,
                      RefreshTokenRepository refreshTokens,
                      PasswordEncoder passwordEncoder,
                      JwtService jwtService,
                      OutboxService outboxService,
                      @Value("${campus.auth.refresh-token-ttl}") Duration refreshTokenTtl,
                      @Value("${campus.auth.access-token-ttl}") Duration accessTokenTtl) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.outboxService = outboxService;
        this.refreshTokenTtl = refreshTokenTtl;
        this.accessTokenTtl = accessTokenTtl;
    }

    @Transactional
    public UserResponse register(String email, String fullName, String password) {
        return createUser(email, fullName, password, UserRole.ETUDIANT);
    }

    @Transactional
    public UserResponse createManagedUser(String email, String fullName, String password,
                                          UserRole role, String requesterRole) {
        requireAdmin(requesterRole);
        return createUser(email, fullName, password, role);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listUsers(String requesterRole, int page, int size) {
        requireAdmin(requesterRole);
        validatePage(page, size);
        return users.findAllByOrderByCreatedAtDesc(
                        PageRequest.of(page, size, Sort.by("createdAt").descending()))
                .map(UserResponse::from);
    }

    @Transactional
    public UserResponse changeUserRole(UUID userId, UserRole role, String requesterRole) {
        requireAdmin(requesterRole);
        UserAccount user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "Compte introuvable"));
        if (user.getRole() == UserRole.ADMIN && role != UserRole.ADMIN
                && users.countByRoleAndEnabledTrue(UserRole.ADMIN) <= 1) {
            throw ApiException.conflict("LAST_ADMIN_REQUIRED",
                    "Le dernier compte administrateur ne peut pas perdre son rôle");
        }
        if (user.getRole() != role) {
            user.changeRole(role);
            refreshTokens.findAllByUser_IdAndRevokedAtIsNull(userId)
                    .forEach(token -> token.revoke(Instant.now()));
            outboxService.recordUserRoleChanged(user);
        }
        return UserResponse.from(user);
    }

    @Transactional
    public void bootstrapAdmin(String email, String fullName, String password) {
        String normalizedEmail = normalizeEmail(email);
        Optional<UserAccount> existing = users.findByEmailForUpdate(normalizedEmail);
        if (existing.isPresent()) {
            if (existing.get().getRole() != UserRole.ADMIN) {
                throw new IllegalStateException("Le compte bootstrap configuré existe mais n'est pas ADMIN");
            }
            return;
        }
        createUser(email, fullName, password, UserRole.ADMIN);
    }

    private UserResponse createUser(String email, String fullName, String password, UserRole role) {
        PasswordPolicy.validate(password);
        String normalizedEmail = normalizeEmail(email);
        if (users.existsByEmail(normalizedEmail)) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "Cette adresse e-mail est déjà utilisée");
        }

        UserAccount user = new UserAccount(normalizedEmail, fullName.trim(),
                passwordEncoder.encode(password), role);
        UserAccount created;
        try {
            created = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "Cette adresse e-mail est déjà utilisée");
        }
        outboxService.recordUserCreated(created);
        return UserResponse.from(created);
    }

    private static void requireAdmin(String role) {
        if (!Roles.ADMIN.equals(role)) {
            throw ApiException.forbidden("ADMIN_REQUIRED", "Cette opération est réservée à l'administration");
        }
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE",
                    "La page doit être positive et la taille comprise entre 1 et 100");
        }
    }

    @Transactional
    public TokenResult login(String email, String password) {
        Optional<UserAccount> candidate = users.findByEmailForUpdate(normalizeEmail(email));
        if (candidate.isEmpty()) {
            return TokenResult.failed();
        }

        UserAccount user = candidate.get();
        Instant now = Instant.now();
        if (!user.isEnabled() || (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now))) {
            return TokenResult.failed();
        }
        if (user.getLockedUntil() != null) {
            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_LOGINS) {
                user.setLockedUntil(now.plus(LOCK_DURATION));
            }
            return TokenResult.failed();
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        return TokenResult.succeeded(createTokenPair(user, UUID.randomUUID(), now));
    }

    @Transactional
    public TokenResult refresh(String rawToken) {
        Instant now = Instant.now();
        String tokenHash = hash(rawToken);
        Optional<RefreshToken> snapshot = refreshTokens.findByTokenHash(tokenHash);
        if (snapshot.isEmpty()) {
            return TokenResult.failed();
        }
        UUID userId = snapshot.get().getUser().getId();
        if (users.findByIdForUpdate(userId).isEmpty()) {
            return TokenResult.failed();
        }
        Optional<RefreshToken> found = refreshTokens.findByTokenHashForUpdate(tokenHash);
        if (found.isEmpty()) {
            return TokenResult.failed();
        }

        RefreshToken current = found.get();
        if (current.getRevokedAt() != null) {
            revokeFamily(current.getFamilyId(), now);
            return TokenResult.failed();
        }
        if (!current.getExpiresAt().isAfter(now) || !current.getUser().isEnabled()) {
            current.revoke(now);
            return TokenResult.failed();
        }

        current.revoke(now);
        return TokenResult.succeeded(createTokenPair(current.getUser(), current.getFamilyId(), now));
    }

    @Transactional
    public void logout(UUID userId, String rawToken) {
        users.findByIdForUpdate(userId).ifPresent(user ->
                refreshTokens.findByTokenHashForUpdate(hash(rawToken))
                .filter(token -> token.getUser().getId().equals(userId))
                .ifPresent(token -> revokeFamily(token.getFamilyId(), Instant.now())));
    }

    @Transactional
    public UserResponse getCurrentUser(UUID userId) {
        return users.findById(userId)
                .filter(UserAccount::isEnabled)
                .map(UserResponse::from)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "Compte indisponible"));
    }

    @Transactional
    public boolean changePassword(UUID userId, String currentPassword, String newPassword) {
        UserAccount user = users.findByIdForUpdate(userId).filter(UserAccount::isEnabled).orElse(null);
        if (user == null || currentPassword.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            return false;
        }
        PasswordPolicy.validate(newPassword);
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("PASSWORD_UNCHANGED", "Le nouveau mot de passe doit être différent");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        refreshTokens.findAllByUser_IdAndRevokedAtIsNull(userId).forEach(token -> token.revoke(Instant.now()));
        return true;
    }

    private AuthTokens createTokenPair(UserAccount user, UUID familyId, Instant now) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String rawRefreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(user, hash(rawRefreshToken), familyId,
                now.plus(refreshTokenTtl), now));
        return new AuthTokens(jwtService.issue(user.getId(), user.getEmail(), user.getRole().claimValue()),
                rawRefreshToken, "Bearer", accessTokenTtl.toSeconds());
    }

    private void revokeFamily(UUID familyId, Instant now) {
        refreshTokens.findAllByFamilyIdAndRevokedAtIsNull(familyId)
                .forEach(token -> token.revoke(now));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 n'est pas disponible", e);
        }
    }

    public record TokenResult(AuthTokens tokens) {
        public static TokenResult succeeded(AuthTokens tokens) {
            return new TokenResult(tokens);
        }

        public static TokenResult failed() {
            return new TokenResult(null);
        }

        public boolean succeeded() {
            return tokens != null;
        }
    }
}
