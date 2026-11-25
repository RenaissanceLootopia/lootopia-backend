package org.example.lootopiabackend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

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
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Connexion, POST /api/auth/login (EF-002, RG-23, RG-24, ADR-002). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LoginIntegrationTest {

    private static final String EMAIL = "orga@exemple.fr";
    private static final String PASSWORD = "motdepasse-orga";
    private static final String ORGANIZER_ROUTE = "/api/test-errors/organizer-only";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtEncoder jwtEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UUID organizerId;

    @BeforeEach
    void createOrganizer() throws Exception {
        jdbcTemplate.update("delete from audit_event");
        jdbcTemplate.update("delete from users");
        organizerId = register(EMAIL, "orga", PASSWORD, "ORGANISATEUR");
    }

    @Test
    void validCredentialsReturnBothTokensAndAccessTokenOpensProtectedRoute() throws Exception {
        JsonNode body = json(login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.id").value(organizerId.toString()))
                .andExpect(jsonPath("$.user.pseudo").value("orga"))
                .andExpect(jsonPath("$.user.role").value("ORGANISATEUR"))
                .andExpect(jsonPath("$.user.email").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist()));

        assertThat(body.get("refreshToken").asString()).isNotBlank();
        mockMvc.perform(get(ORGANIZER_ROUTE).header(HttpHeaders.AUTHORIZATION, bearer(body)))
                .andExpect(status().isOk());
        assertThat(countEvents("LOGIN_SUCCESS", organizerId)).isEqualTo(1);
    }

    @Test
    void loginIgnoresEmailCase() throws Exception {
        login("Orga@Exemple.FR", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void accessTokenCarriesIdAndRoleForAccessControl() throws Exception {
        UUID playerId = register("joueur@exemple.fr", "joueur", PASSWORD, "JOUEUR");
        JsonNode body = json(login("joueur@exemple.fr", PASSWORD).andExpect(status().isOk()));

        // Le rôle du jeton est appliqué, et le sub permet de journaliser l'accès refusé avec l'id du joueur.
        mockMvc.perform(get(ORGANIZER_ROUTE).header(HttpHeaders.AUTHORIZATION, bearer(body)))
                .andExpect(status().isForbidden());
        assertThat(countEvents("ACCESS_DENIED", playerId)).isEqualTo(1);
    }

    @Test
    void expiredAccessTokenIsRejected() throws Exception {
        Instant past = Instant.now().minus(Duration.ofMinutes(20));
        String token = sign(jwtEncoder, past, past.plus(Duration.ofMinutes(15)));

        callProtectedRoute(token).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/errors/unauthenticated"));
    }

    @Test
    void accessTokenSignedWithAnotherKeyIsRejected() throws Exception {
        byte[] otherKey = "une-autre-cle-qui-nest-pas-celle-de-lapi-42".getBytes(StandardCharsets.UTF_8);
        JwtEncoder otherEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(otherKey, "HmacSHA256")));
        String token = sign(otherEncoder, Instant.now(), Instant.now().plus(Duration.ofMinutes(15)));

        callProtectedRoute(token).andExpect(status().isUnauthorized());
    }

    @Test
    void modifiedAccessTokenIsRejected() throws Exception {
        UUID playerId = register("joueur@exemple.fr", "joueur", PASSWORD, "JOUEUR");
        String token = json(login("joueur@exemple.fr", PASSWORD)).get("accessToken").asString();
        String[] parts = token.split("\\.");
        // Un joueur qui se donne le rôle Organisateur en réécrivant le contenu du jeton.
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + playerId + "\",\"role\":\"ORGANISATEUR\",\"exp\":"
                        + Instant.now().plusSeconds(900).getEpochSecond() + "}").getBytes(StandardCharsets.UTF_8));

        callProtectedRoute(parts[0] + "." + forgedPayload + "." + parts[2]).andExpect(status().isUnauthorized());
    }

    @Test
    void malformedAccessTokenIsRejected() throws Exception {
        callProtectedRoute("pas-un-jwt").andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unknownEmailAndWrongPasswordGiveExactlyTheSameResponse() throws Exception {
        String unknownEmail = login("inconnu@exemple.fr", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String wrongPassword = login(EMAIL, "mauvais-mot-de-passe")
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(wrongPassword).isEqualTo(unknownEmail);
        assertThat(json(unknownEmail).get("detail").asString()).isEqualTo(LoginService.BAD_CREDENTIALS);
        // RG-17 : e-mail inconnu journalisé sans compte, mauvais mot de passe avec le compte.
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from audit_event where type = 'LOGIN_FAILURE' and user_id is null", Integer.class))
                .isEqualTo(1);
        assertThat(countEvents("LOGIN_FAILURE", organizerId)).isEqualTo(1);
    }

    @Test
    void rg23SixthAttemptAfterFiveFailuresIsLockedEvenWithRightPassword() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(EMAIL, "mauvais-mot-de-passe").andExpect(status().isUnauthorized());
        }

        login(EMAIL, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/too-many-attempts"))
                .andExpect(jsonPath("$.detail").value(LoginService.LOCKED))
                .andExpect(jsonPath("$.retryAfterSeconds").value(allOf(greaterThan(0), lessThanOrEqualTo(900))))
                .andExpect(jsonPath("$.accessToken").doesNotExist());

        assertThat(countEvents("LOGIN_LOCKED", organizerId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select count(*) from refresh_token", Integer.class)).isZero();
    }

    @Test
    void rg23FourFailuresDoNotLockTheAccount() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(EMAIL, "mauvais-mot-de-passe").andExpect(status().isUnauthorized());
        }

        login(EMAIL, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void rg23LockIsStillActiveTenMinutesLater() throws Exception {
        insertEvent("LOGIN_LOCKED", Duration.ofMinutes(10));

        login(EMAIL, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.retryAfterSeconds").value(allOf(greaterThan(290), lessThanOrEqualTo(300))));
    }

    @Test
    void rg23LockEndsAfterFifteenMinutes() throws Exception {
        for (int i = 0; i < 5; i++) {
            insertEvent("LOGIN_FAILURE", Duration.ofMinutes(17));
        }
        insertEvent("LOGIN_LOCKED", Duration.ofMinutes(16));

        login(EMAIL, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void rg24RefreshTokenIsOnlyStoredAsSha256Hash() throws Exception {
        String refreshToken = json(login(EMAIL, PASSWORD)).get("refreshToken").asString();

        assertThat(Base64.getUrlDecoder().decode(refreshToken)).hasSizeGreaterThanOrEqualTo(32);
        String stored = jdbcTemplate.queryForObject(
                "select token_hash from refresh_token where user_id = ?", String.class, organizerId);
        assertThat(stored).isEqualTo(TokenService.sha256(refreshToken)).isNotEqualTo(refreshToken);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from refresh_token where token_hash = ? or cast(id as text) = ?",
                Integer.class, refreshToken, refreshToken)).isZero();
        Timestamp expiresAt = jdbcTemplate.queryForObject(
                "select expires_at from refresh_token where user_id = ?", Timestamp.class, organizerId);
        assertThat(Duration.between(Instant.now(), expiresAt.toInstant()))
                .isBetween(Duration.ofDays(7).minusMinutes(1), Duration.ofDays(7));
    }

    @Test
    void expiredAccessTokenDoesNotBlockLogin() throws Exception {
        Instant past = Instant.now().minus(Duration.ofMinutes(20));
        String expired = sign(jwtEncoder, past, past.plus(Duration.ofMinutes(15)));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired)
                        .content(loginBody(EMAIL, PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void missingFieldsReturn400() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/validation"));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(email, password)));
    }

    private ResultActions callProtectedRoute(String token) throws Exception {
        return mockMvc.perform(get(ORGANIZER_ROUTE).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private UUID register(String email, String pseudo, String password, String role) throws Exception {
        String response = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "pseudo": "%s", "password": "%s", "role": "%s",
                                 "acceptTerms": true, "ageConfirmed": true}
                                """.formatted(email, pseudo, password, role)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json(response).get("id").asString());
    }

    private String sign(JwtEncoder encoder, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(organizerId.toString())
                .claim("role", "ORGANISATEUR")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private void insertEvent(String type, Duration ago) {
        jdbcTemplate.update("insert into audit_event (type, user_id, occurred_at) values (?, ?, ?)",
                type, organizerId, Timestamp.from(Instant.now().minus(ago)));
    }

    private int countEvents(String type, UUID userId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from audit_event where type = ? and user_id = ?", Integer.class, type, userId);
    }

    private static String loginBody(String email, String password) {
        return "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}";
    }

    private static String bearer(JsonNode loginBody) {
        return "Bearer " + loginBody.get("accessToken").asString();
    }

    private JsonNode json(ResultActions actions) throws Exception {
        return json(actions.andReturn().getResponse().getContentAsString());
    }

    private JsonNode json(String content) {
        return objectMapper.readTree(content);
    }
}
