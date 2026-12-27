package ma.smartcampus.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.auth.repository.OutboxEventRepository;
import ma.smartcampus.auth.repository.UserAccountRepository;
import ma.smartcampus.auth.service.AuthService;
import ma.smartcampus.common.event.Topics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@SpringBootTest
@AutoConfigureMockMvc
class AuthServiceIntegrationTest {

    private static final String PASSWORD = "CampusPassword1!";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    OutboxEventRepository outbox;

    @Autowired
    UserAccountRepository users;

    @Autowired
    AuthService authService;

    @Test
    void registration_login_and_me_return_student_identity() throws Exception {
        String email = uniqueEmail();
        register(email);
        assertThat(outbox.countByTopic(Topics.USER_CREATED)).isGreaterThan(0);

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn();

        String accessToken = objectMapper.readTree(login.getResponse().getContentAsString())
                .get("accessToken").asText();
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("ETUDIANT"));
    }

    @Test
    void reuse_of_rotated_refresh_token_revokes_the_whole_family() throws Exception {
        String email = uniqueEmail();
        register(email);
        String originalToken = login(email);

        MvcResult rotation = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", originalToken)))
                .andExpect(status().isOk())
                .andReturn();
        String rotatedToken = objectMapper.readTree(rotation.getResponse().getContentAsString())
                .get("refreshToken").asText();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", originalToken)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", rotatedToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwks_is_public_and_contains_no_private_key_material() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.toString()).doesNotContain("\"d\"");
    }

    @Test
    void weak_password_is_rejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", uniqueEmail(), "fullName", "Test User", "password", "weakPassword1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
    }

    @Test
    void current_user_requires_a_valid_access_token() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void only_admins_can_create_accounts_with_privileged_roles() throws Exception {
        String managedEmail = uniqueEmail();
        String request = json("email", managedEmail, "fullName", "Teacher User",
                "password", PASSWORD, "role", "ENSEIGNANT");

        mockMvc.perform(post("/api/v1/users/admin")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                                .claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));

        MvcResult created = mockMvc.perform(post("/api/v1/users/admin")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                                .claim("role", "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ENSEIGNANT"))
                .andReturn();
        UUID userId = UUID.fromString(objectMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asText());
        String refreshToken = login(managedEmail);

        mockMvc.perform(get("/api/v1/users/admin")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                                .claim("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());

        mockMvc.perform(put("/api/v1/users/admin/" + userId + "/role")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                                .claim("role", "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("role", "ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ETUDIANT"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", refreshToken)))
                .andExpect(status().isUnauthorized());
        assertThat(outbox.countByTopic(Topics.USER_ROLE_CHANGED)).isGreaterThan(0);
    }

    @Test
    void bootstrap_admin_does_not_demote_an_existing_account() throws Exception {
        String email = uniqueEmail();
        register(email);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> authService.bootstrapAdmin(email, "Campus Admin", PASSWORD))
                .isInstanceOf(IllegalStateException.class);
        assertThat(users.findByEmail(email).orElseThrow().getRole().claimValue()).isEqualTo("ETUDIANT");
    }

    @Test
    void bootstrap_creates_admin_and_the_last_admin_cannot_be_demoted() throws Exception {
        String email = uniqueEmail();
        authService.bootstrapAdmin(email, "Campus Admin", PASSWORD);
        authService.bootstrapAdmin(email, "Campus Admin", PASSWORD);
        var admin = users.findByEmail(email).orElseThrow();

        assertThat(admin.getRole().claimValue()).isEqualTo("ADMIN");
        mockMvc.perform(put("/api/v1/users/admin/" + admin.getId() + "/role")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString())
                                .claim("role", "ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("role", "ENSEIGNANT")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_ADMIN_REQUIRED"));
        assertThat(users.findByEmail(email).orElseThrow().getRole().claimValue()).isEqualTo("ADMIN");
    }

    private void register(String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "fullName", "Campus User", "password", PASSWORD,
                                "role", "ADMIN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ETUDIANT"));
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", email, "password", PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("refreshToken").asText();
    }

    private String json(String... pairs) throws Exception {
        var object = objectMapper.createObjectNode();
        for (int i = 0; i < pairs.length; i += 2) {
            object.put(pairs[i], pairs[i + 1]);
        }
        return objectMapper.writeValueAsString(object);
    }

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@campus.ma";
    }
}
