package org.example.lootopiabackend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Rafraîchissement, déconnexion et route /me (EF-003, EF-004, RG-24). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SessionIntegrationTest {

    private static final String EMAIL = "joueur@exemple.fr";
    private static final String PASSWORD = "motdepasse-joueur";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UUID userId;

    @BeforeEach
    void createPlayer() throws Exception {
        jdbcTemplate.update("delete from audit_event");
        jdbcTemplate.update("delete from users");
        String response = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "pseudo": "joueur", "password": "%s", "role": "JOUEUR",
                                 "acceptTerms": true, "ageConfirmed": true}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        userId = UUID.fromString(objectMapper.readTree(response).get("id").asString());
    }

    @Test
    void refreshReturnsNewWorkingPair() throws Exception {
        JsonNode session = login();

        JsonNode refreshed = json(refresh(text(session, "refreshToken"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.id").value(userId.toString())));

        assertThat(text(refreshed, "refreshToken")).isNotEqualTo(text(session, "refreshToken"));
        me(text(refreshed, "accessToken")).andExpect(status().isOk());
    }

    @Test
    void rg24OldRefreshTokenIsRefusedAfterRotation() throws Exception {
        String oldToken = text(login(), "refreshToken");
        refresh(oldToken).andExpect(status().isOk());

        refresh(oldToken)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/unauthenticated"))
                .andExpect(jsonPath("$.detail").value(SessionService.INVALID_SESSION));
    }

    @Test
    void rg24ReusedRefreshTokenRevokesAllSessionsOfTheAccount() throws Exception {
        String stolen = text(login(), "refreshToken");
        String otherDevice = text(login(), "refreshToken");
        String rotated = text(json(refresh(stolen).andExpect(status().isOk())), "refreshToken");

        refresh(stolen).andExpect(status().isUnauthorized());

        // Le jeton réutilisé fait tomber la session qui l'a remplacé et celle de l'autre appareil.
        refresh(rotated).andExpect(status().isUnauthorized());
        refresh(otherDevice).andExpect(status().isUnauthorized());
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from refresh_token where user_id = ? and revoked_at is null", Integer.class, userId))
                .isZero();
    }

    @Test
    void refreshTokenIsRefusedAfterLogout() throws Exception {
        String refreshToken = text(login(), "refreshToken");

        logout(refreshToken).andExpect(status().isNoContent());

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutAlwaysAnswers204() throws Exception {
        String refreshToken = text(login(), "refreshToken");
        logout(refreshToken).andExpect(status().isNoContent());

        logout(refreshToken).andExpect(status().isNoContent()).andExpect(content().string(""));
        logout("jeton-inconnu").andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @Test
    void logoutOnlyClosesThatSession() throws Exception {
        String first = text(login(), "refreshToken");
        String second = text(login(), "refreshToken");

        logout(first).andExpect(status().isNoContent());

        refresh(second).andExpect(status().isOk());
    }

    @Test
    void expiredRefreshTokenIsRefused() throws Exception {
        String refreshToken = text(login(), "refreshToken");
        Instant now = Instant.now();
        jdbcTemplate.update("update refresh_token set created_at = ?, expires_at = ? where token_hash = ?",
                Timestamp.from(now.minus(Duration.ofDays(8))), Timestamp.from(now.minus(Duration.ofDays(1))),
                TokenService.sha256(refreshToken));

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownRefreshTokenIsRefused() throws Exception {
        refresh("jeton-qui-n-existe-pas").andExpect(status().isUnauthorized());
    }

    @Test
    void missingRefreshTokenReturns400() throws Exception {
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("refreshToken"));
    }

    @Test
    void refreshWorksWithAnExpiredAccessTokenInHeader() throws Exception {
        JsonNode session = login();

        // Le front peut renvoyer son ancien jeton d'accès par erreur : il ne doit pas bloquer le rafraîchissement.
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-expire")
                        .content(refreshBody(text(session, "refreshToken"))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer jeton-expire")
                        .content(refreshBody("x")))
                .andExpect(status().isNoContent());
    }

    @Test
    void meWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/errors/unauthenticated"));
    }

    @Test
    void meReturnsConnectedUserWithoutPassword() throws Exception {
        me(text(login(), "accessToken"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.pseudo").value("joueur"))
                .andExpect(jsonPath("$.role").value("JOUEUR"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString(PASSWORD))));
    }

    @Test
    void meWithTokenOfDeletedAccountReturns401() throws Exception {
        String accessToken = text(login(), "accessToken");
        jdbcTemplate.update("delete from users where id = ?", userId);

        me(accessToken).andExpect(status().isUnauthorized());
    }

    private JsonNode login() throws Exception {
        return json(mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"" + EMAIL + "\", \"password\": \"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refreshToken)));
    }

    private ResultActions logout(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refreshToken)));
    }

    private ResultActions me(String accessToken) throws Exception {
        return mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private static String refreshBody(String refreshToken) {
        return "{\"refreshToken\": \"" + refreshToken + "\"}";
    }

    private static String text(JsonNode node, String field) {
        return node.get(field).asString();
    }

    private JsonNode json(ResultActions actions) throws Exception {
        return objectMapper.readTree(actions.andReturn().getResponse().getContentAsString());
    }
}
