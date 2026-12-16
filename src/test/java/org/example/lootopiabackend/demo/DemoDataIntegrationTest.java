package org.example.lootopiabackend.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.example.lootopiabackend.auth.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.ObjectMapper;

/**
 * Jeu de démonstration chargé avec le profil "demo" (EF-033, CR-10). Le contexte lance déjà le chargement au
 * démarrage ; chaque test repart d'une base vide et appelle {@link DemoDataLoader#load()} lui-même.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Import(TestcontainersConfiguration.class)
class DemoDataIntegrationTest {

    private static final String PUBLISHED_1 = "Les secrets de l'île de Nantes";
    private static final String PUBLISHED_2 = "Promenade au Jardin des Plantes";
    private static final String DRAFT = "Brouillon : énigmes du château des ducs";

    @Autowired
    private DemoDataLoader loader;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Validator validator;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void emptyDatabase() {
        jdbcTemplate.update("delete from hunt");
        jdbcTemplate.update("delete from audit_event");
        jdbcTemplate.update("delete from users");
    }

    @Test
    void onEmptyDatabaseCreatesTwoAccountsAndTwoPublishedHunts() {
        loader.load();

        assertThat(jdbcTemplate.queryForList("select email from users", String.class))
                .containsExactlyInAnyOrder(DemoData.ORGANIZER_EMAIL, DemoData.PLAYER_EMAIL);
        assertThat(jdbcTemplate.queryForList("select title from hunt where status = 'PUBLIEE'", String.class))
                .containsExactlyInAnyOrder(PUBLISHED_1, PUBLISHED_2);
        assertThat(jdbcTemplate.queryForList("select title from hunt where status = 'BROUILLON'", String.class))
                .containsExactly(DRAFT);
    }

    @Test
    void rg05PublishedHuntsHaveAtLeastTwoCompleteStepsOfBothTypes() {
        loader.load();

        // RG-05 : la publication est passée par HuntService, une chasse incomplète aurait fait échouer le chargement.
        for (String title : new String[] {PUBLISHED_1, PUBLISHED_2}) {
            Map<String, Object> counts = jdbcTemplate.queryForMap("""
                    select count(*) as steps,
                           count(*) filter (where s.type = 'ENIGME') as enigmes,
                           count(*) filter (where s.type = 'CODE_LIEU') as codes,
                           count(*) filter (where s.hint is null or s.expected_answer is null) as incomplete
                    from hunt_step s join hunt h on h.id = s.hunt_id where h.title = ?""", title);
            assertThat((Long) counts.get("steps")).isGreaterThanOrEqualTo(2);
            assertThat((Long) counts.get("enigmes")).isPositive();
            assertThat((Long) counts.get("codes")).isPositive();
            assertThat((Long) counts.get("incomplete")).isZero();
        }
    }

    @Test
    void rg02DemoPasswordsFollowTheRulesAndAreStoredHashedWithBcrypt() {
        // RG-02 : les comptes de démonstration respectent les mêmes contraintes qu'une inscription.
        for (RegisterRequest request : new RegisterRequest[] {DemoData.ORGANIZER, DemoData.PLAYER}) {
            Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);
            assertThat(violations).as(request.email()).isEmpty();
        }

        loader.load();

        assertThat(jdbcTemplate.queryForList("select password_hash from users", String.class))
                .allSatisfy(hash -> assertThat(hash).startsWith("$2").doesNotContain("Demo"));
    }

    @Test
    void secondRunCreatesNoDuplicateAndDoesNotFail() {
        loader.load();
        loader.load();

        assertThat(jdbcTemplate.queryForObject("select count(*) from users", Long.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("select count(*) from hunt", Long.class)).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject("select count(*) from hunt_step", Long.class)).isEqualTo(6);
    }

    @Test
    void secondRunCompletesWhatIsMissing() {
        loader.load();
        jdbcTemplate.update("delete from hunt where title = ?", PUBLISHED_2);

        loader.load();

        assertThat(jdbcTemplate.queryForList("select title from hunt where status = 'PUBLIEE'", String.class))
                .containsExactlyInAnyOrder(PUBLISHED_1, PUBLISHED_2);
    }

    @Test
    void accountWithDemoEmailButWrongRoleStopsTheLoading() {
        jdbcTemplate.update("""
                insert into users (id, email, pseudo, password_hash, role, terms_accepted_at, created_at)
                values (gen_random_uuid(), ?, 'Usurpateur', 'x', 'JOUEUR', now(), now())""",
                DemoData.ORGANIZER_EMAIL);

        assertThatThrownBy(loader::load)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(DemoData.ORGANIZER_EMAIL);
    }

    @Test
    void playerLogsInAndSeesBothPublishedHuntsInCatalog() throws Exception {
        loader.load();
        String token = login(DemoData.PLAYER_EMAIL, DemoData.PLAYER_PASSWORD);

        mockMvc.perform(get("/api/hunts").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder(PUBLISHED_1, PUBLISHED_2)));
    }

    @Test
    void organizerLogsInAndSeesOwnThreeHunts() throws Exception {
        loader.load();
        String token = login(DemoData.ORGANIZER_EMAIL, DemoData.ORGANIZER_PASSWORD);

        mockMvc.perform(get("/api/organizer/hunts").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder(PUBLISHED_1, PUBLISHED_2, DRAFT)))
                .andExpect(jsonPath("$[?(@.status == 'BROUILLON')].missing[0].code").value("DESCRIPTION_MISSING"));
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }
}
