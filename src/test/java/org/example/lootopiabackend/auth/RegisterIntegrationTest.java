package org.example.lootopiabackend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.stream.Stream;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Inscription, POST /api/auth/register (EF-001). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RegisterIntegrationTest {

    private static final String PASSWORD_12 = "motdepasse12";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void emptyUsers() {
        jdbcTemplate.update("delete from users");
    }

    @Test
    void validRegistrationCreatesAccountAndRecordsTermsAcceptance() throws Exception {
        Instant before = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        register(body("alice@exemple.fr", "Alice_42", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.email").value("alice@exemple.fr"))
                .andExpect(jsonPath("$.pseudo").value("Alice_42"))
                .andExpect(jsonPath("$.role").value("JOUEUR"));

        Map<String, Object> row = jdbcTemplate.queryForMap("select * from users where email = 'alice@exemple.fr'");
        assertThat(row.get("role")).isEqualTo("JOUEUR");
        // RG-22 : la date d'acceptation des conditions est enregistrée.
        assertThat(((Timestamp) row.get("terms_accepted_at")).toInstant()).isAfterOrEqualTo(before);
    }

    @Test
    void organizerCanRegister() throws Exception {
        register(body("orga@exemple.fr", "orga", PASSWORD_12, "ORGANISATEUR", true, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ORGANISATEUR"));
    }

    @Test
    void emailIsStoredInLowerCase() throws Exception {
        register(body("Bob@Exemple.FR", "bob", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("bob@exemple.fr"));
    }

    @Test
    void rg01SameEmailWithDifferentCaseReturns409() throws Exception {
        register(body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated());

        register(body("Alice@Exemple.fr", "autre", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/conflict"))
                .andExpect(jsonPath("$.detail").value(AuthService.EMAIL_TAKEN));
    }

    @Test
    void rg01SamePseudoWithDifferentCaseReturns409() throws Exception {
        register(body("alice@exemple.fr", "Alice", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated());

        register(body("autre@exemple.fr", "aLICE", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(AuthService.PSEUDO_TAKEN));
    }

    @Test
    void rg01EmailAndPseudoBothTakenReturns409NamingBoth() throws Exception {
        register(body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated());

        register(body("alice@exemple.fr", "alice", PASSWORD_12, "ORGANISATEUR", true, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(AuthService.BOTH_TAKEN));
    }

    @Test
    void rg02PasswordIsStoredAsBcryptHash() throws Exception {
        register(body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated());

        String storedHash = jdbcTemplate.queryForObject(
                "select password_hash from users where email = 'alice@exemple.fr'", String.class);
        assertThat(storedHash).isNotEqualTo(PASSWORD_12).matches("^\\$2[aby]\\$\\d{2}\\$.{53}$");
        assertThat(passwordEncoder.matches(PASSWORD_12, storedHash)).isTrue();
    }

    @Test
    void rg02ResponseNeverContainsPasswordOrHash() throws Exception {
        String response = register(body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString(PASSWORD_12))))
                .andReturn().getResponse().getContentAsString();

        String storedHash = jdbcTemplate.queryForObject(
                "select password_hash from users where email = 'alice@exemple.fr'", String.class);
        assertThat(response).doesNotContain(storedHash);
    }

    /** ENF-009 : un refus 400 pour chaque règle de saisie, avec le champ fautif. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRequests")
    void invalidFieldReturns400WithField(String rule, String requestBody, String field) throws Exception {
        register(requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/validation"))
                .andExpect(jsonPath("$.errors[*].field").value(hasItem(field)));

        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Integer.class)).isZero();
    }

    static Stream<Arguments> invalidRequests() {
        return Stream.of(
                Arguments.of("RG-01 e-mail mal formé",
                        body("alice.exemple.fr", "alice", PASSWORD_12, "JOUEUR", true, true), "email"),
                Arguments.of("RG-01 e-mail sans domaine complet",
                        body("alice@exemple", "alice", PASSWORD_12, "JOUEUR", true, true), "email"),
                Arguments.of("RG-01 e-mail absent",
                        body(null, "alice", PASSWORD_12, "JOUEUR", true, true), "email"),
                Arguments.of("RG-01 pseudo trop court (2)",
                        body("alice@exemple.fr", "al", PASSWORD_12, "JOUEUR", true, true), "pseudo"),
                Arguments.of("RG-01 pseudo trop long (21)",
                        body("alice@exemple.fr", "a".repeat(21), PASSWORD_12, "JOUEUR", true, true), "pseudo"),
                Arguments.of("RG-01 pseudo avec caractère interdit",
                        body("alice@exemple.fr", "alice!", PASSWORD_12, "JOUEUR", true, true), "pseudo"),
                Arguments.of("RG-01 pseudo avec espace",
                        body("alice@exemple.fr", "ali ce", PASSWORD_12, "JOUEUR", true, true), "pseudo"),
                Arguments.of("RG-02 mot de passe de 11 caractères",
                        body("alice@exemple.fr", "alice", "a".repeat(11), "JOUEUR", true, true), "password"),
                Arguments.of("RG-02 mot de passe de 65 caractères",
                        body("alice@exemple.fr", "alice", "a".repeat(65), "JOUEUR", true, true), "password"),
                Arguments.of("RG-03 rôle absent",
                        body("alice@exemple.fr", "alice", PASSWORD_12, null, true, true), "role"),
                Arguments.of("RG-03 rôle inconnu",
                        body("alice@exemple.fr", "alice", PASSWORD_12, "ADMIN", true, true), "role"),
                Arguments.of("RG-22 conditions refusées",
                        body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", false, true), "acceptTerms"),
                Arguments.of("RG-22 conditions absentes",
                        body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", null, true), "acceptTerms"),
                Arguments.of("RG-27 âge non confirmé",
                        body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", true, false), "ageConfirmed"),
                Arguments.of("RG-27 âge absent",
                        body("alice@exemple.fr", "alice", PASSWORD_12, "JOUEUR", true, null), "ageConfirmed"));
    }

    @Test
    void rg02PasswordOf64CharactersIsAccepted() throws Exception {
        register(body("alice@exemple.fr", "alice", "a".repeat(64), "JOUEUR", true, true))
                .andExpect(status().isCreated());
    }

    @Test
    void rg01PseudoOf3And20CharactersIsAccepted() throws Exception {
        register(body("a@exemple.fr", "a-_", PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated());
        register(body("b@exemple.fr", "b".repeat(20), PASSWORD_12, "JOUEUR", true, true))
                .andExpect(status().isCreated());
    }

    private ResultActions register(String requestBody) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    /** Construit le corps JSON ; un argument null fait disparaître le champ. */
    private static String body(String email, String pseudo, String password, String role,
            Boolean acceptTerms, Boolean ageConfirmed) {
        StringBuilder json = new StringBuilder("{");
        appendField(json, "email", email == null ? null : quote(email));
        appendField(json, "pseudo", pseudo == null ? null : quote(pseudo));
        appendField(json, "password", password == null ? null : quote(password));
        appendField(json, "role", role == null ? null : quote(role));
        appendField(json, "acceptTerms", acceptTerms == null ? null : acceptTerms.toString());
        appendField(json, "ageConfirmed", ageConfirmed == null ? null : ageConfirmed.toString());
        return json.append("}").toString();
    }

    private static void appendField(StringBuilder json, String name, String value) {
        if (value == null) {
            return;
        }
        if (json.length() > 1) {
            json.append(',');
        }
        json.append('"').append(name).append("\":").append(value);
    }

    private static String quote(String value) {
        return "\"" + value + "\"";
    }
}
