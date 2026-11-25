package org.example.lootopiabackend.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Journal des événements sensibles (EF-030, RG-17, CR-09). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class AuditIntegrationTest {

    private static final String EMAIL = "Journal.Test@Exemple.fr";
    private static final String PASSWORD = "secret-du-test-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuditService auditService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void emptyTables() {
        jdbcTemplate.update("delete from audit_event");
        jdbcTemplate.update("delete from users");
    }

    @Test
    void rg17PlayerOnOrganizerRouteRecordsAccessDeniedWithPlayerId() throws Exception {
        UUID playerId = registerPlayer();

        mockMvc.perform(get("/api/test-errors/organizer-only").with(user(playerId.toString()).roles("JOUEUR")))
                .andExpect(status().isForbidden());

        List<Map<String, Object>> rows = jdbcTemplate.queryForList("select * from audit_event");
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("type")).isEqualTo("ACCESS_DENIED");
        assertThat(rows.get(0).get("user_id")).isEqualTo(playerId);
        assertThat(rows.get(0).get("detail")).isEqualTo("GET /api/test-errors/organizer-only");
    }

    @Test
    void rg17OwnershipForbiddenRecordsAccessDenied() throws Exception {
        UUID playerId = registerPlayer();

        mockMvc.perform(get("/api/test-errors/not-owner").with(user(playerId.toString()).roles("ORGANISATEUR")))
                .andExpect(status().isForbidden());

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = ?",
                Integer.class, playerId)).isEqualTo(1);
    }

    @Test
    void unauthenticatedCallIsNotAnAccessDenied() throws Exception {
        mockMvc.perform(get("/api/test-errors/organizer-only"))
                .andExpect(status().isUnauthorized());

        assertThat(countEvents()).isZero();
    }

    @Test
    void rg17JournalAndLogsNeverContainPasswordOrEmail(CapturedOutput output) throws Exception {
        UUID playerId = registerPlayer();
        // Inscription refusée et corps illisible : les deux passent par le traitement des erreurs.
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody("pas-un-email", PASSWORD)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"" + EMAIL + "\", \"password\": \"" + PASSWORD + "\""))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/test-errors/organizer-only").with(user(playerId.toString()).roles("JOUEUR")))
                .andExpect(status().isForbidden());
        // Connexions échouées : mauvais mot de passe sur un compte connu, puis e-mail inconnu.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(EMAIL, PASSWORD + "-faux")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("inconnu-" + EMAIL, PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(EMAIL, PASSWORD)))
                .andExpect(status().isOk());

        List<String> rows = jdbcTemplate.queryForList(
                "select concat_ws('|', type, user_id, detail) from audit_event", String.class);
        // ACCESS_DENIED, deux LOGIN_FAILURE et LOGIN_SUCCESS
        assertThat(rows).hasSize(4);
        for (String row : rows) {
            String lower = row.toLowerCase(Locale.ROOT);
            assertThat(lower).doesNotContain(PASSWORD).doesNotContain(EMAIL.toLowerCase(Locale.ROOT));
        }
        assertThat(output.getAll()).doesNotContain(PASSWORD)
                .doesNotContainIgnoringCase(EMAIL);
    }

    @Test
    void eventIsKeptWhenCallerTransactionRollsBack() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            auditService.record(AuditEventType.LOGIN_FAILURE, null, null);
            status.setRollbackOnly();
        });

        assertThat(countEvents()).isEqualTo(1);
    }

    @Test
    void journalFailureNeverBreaksCaller() {
        // Compte inexistant : la clé étrangère refuse la ligne, l'appelant ne doit rien voir.
        auditService.record(AuditEventType.LOGIN_SUCCESS, UUID.randomUUID(), null);

        assertThat(countEvents()).isZero();
    }

    @Test
    void longDetailIsTruncatedTo500Characters() {
        auditService.record(AuditEventType.HUNT_CREATED, null, "x".repeat(600));

        assertThat(jdbcTemplate.queryForObject("select length(detail) from audit_event", Integer.class))
                .isEqualTo(500);
    }

    private UUID registerPlayer() throws Exception {
        String response = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(EMAIL, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(response.replaceAll(".*\"id\"\\s*:\\s*\"([^\"]+)\".*", "$1"));
    }

    private static String registerBody(String email, String password) {
        return """
                {"email": "%s", "pseudo": "journal", "password": "%s", "role": "JOUEUR",
                 "acceptTerms": true, "ageConfirmed": true}
                """.formatted(email, password);
    }

    private static String loginBody(String email, String password) {
        return "{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}";
    }

    private int countEvents() {
        return jdbcTemplate.queryForObject("select count(*) from audit_event", Integer.class);
    }
}
