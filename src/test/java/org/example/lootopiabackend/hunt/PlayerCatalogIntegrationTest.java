package org.example.lootopiabackend.hunt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Catalogue des chasses publiées pour le Joueur (EF-020, RG-07, RG-16, ENF-011). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PlayerCatalogIntegrationTest {

    private static final String CATALOG = "/api/hunts";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UUID organizerId;
    private UUID playerId;

    @BeforeEach
    void createAccounts() {
        jdbcTemplate.update("delete from hunt");
        jdbcTemplate.update("delete from audit_event");
        jdbcTemplate.update("delete from users");
        organizerId = insertUser("orga", "ORGANISATEUR");
        playerId = insertUser("joueur", "JOUEUR");
    }

    @Test
    void rg07OnlyPublishedHuntsAreListed() throws Exception {
        UUID draft = insertHunt("Brouillon", "BROUILLON", null, null);
        UUID published = insertHunt("Publiée", "PUBLIEE", "now() - interval '1 day'", null);
        UUID closed = insertHunt("Clôturée", "CLOTUREE", "now() - interval '2 days'", "now()");
        insertSteps(draft, 2);
        insertSteps(published, 3);
        insertSteps(closed, 2);

        mockMvc.perform(get(CATALOG).with(player()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(published.toString()))
                .andExpect(jsonPath("$[0].title").value("Publiée"))
                .andExpect(jsonPath("$[0].location").value("Centre historique"))
                .andExpect(jsonPath("$[0].stepCount").value(3));
    }

    @Test
    void mostRecentlyPublishedHuntsComeFirst() throws Exception {
        UUID older = insertHunt("Ancienne", "PUBLIEE", "now() - interval '3 days'", null);
        UUID newer = insertHunt("Récente", "PUBLIEE", "now() - interval '1 hour'", null);
        jdbcTemplate.update("update hunt set location = null where id = ?", newer);

        mockMvc.perform(get(CATALOG).with(player()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(newer.toString()))
                .andExpect(jsonPath("$[0].location").isEmpty())
                .andExpect(jsonPath("$[0].stepCount").value(0))
                .andExpect(jsonPath("$[1].id").value(older.toString()));
    }

    @Test
    void rg16Enf011CatalogExposesNeitherStepsNorAnswersNorOrganizer() throws Exception {
        UUID published = insertHunt("Publiée", "PUBLIEE", "now()", null);
        insertSteps(published, 2);

        String body = mockMvc.perform(get(CATALOG).with(player()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // RG-16 : seuls les quatre champs du contrat sortent, aucun champ d'étape ni d'Organisateur.
        JsonNode hunt = objectMapper.readTree(body).get(0);
        List<String> fields = new ArrayList<>(hunt.propertyNames());
        assertThat(fields).containsExactlyInAnyOrder("id", "title", "location", "stepCount");
        assertThat(body).doesNotContain("réponse-secrète", "indice-secret", "Une description", "Badge",
                organizerId.toString());
    }

    @Test
    void emptyCatalogGivesEmptyList() throws Exception {
        insertHunt("Brouillon", "BROUILLON", null, null);

        mockMvc.perform(get(CATALOG).with(player()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rg07HuntPublishedByOrganizerAppearsInCatalog() throws Exception {
        String body = mockMvc.perform(post("/api/organizer/hunts").with(organizer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"La ronde des fontaines\", \"description\": \"Une description\", "
                                + "\"location\": \"Saint-Aurèle\", \"badgeLabel\": \"Badge\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String huntId = objectMapper.readTree(body).get("id").asString();

        mockMvc.perform(get(CATALOG).with(player())).andExpect(jsonPath("$", hasSize(0)));

        for (String answer : List.of("un", "deux")) {
            mockMvc.perform(post("/api/organizer/hunts/" + huntId + "/steps").with(organizer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"title\": \"Étape\", \"hint\": \"Un indice\", \"type\": \"ENIGME\", "
                                    + "\"expectedAnswer\": \"" + answer + "\"}"))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/api/organizer/hunts/" + huntId + "/publish").with(organizer()))
                .andExpect(status().isOk());

        mockMvc.perform(get(CATALOG).with(player()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(huntId))
                .andExpect(jsonPath("$[0].title").value("La ronde des fontaines"))
                .andExpect(jsonPath("$[0].location").value("Saint-Aurèle"))
                .andExpect(jsonPath("$[0].stepCount").value(2));
    }

    @Test
    void organizerIsRefusedAndAccessDeniedIsRecorded() throws Exception {
        insertHunt("Publiée", "PUBLIEE", "now()", null);

        mockMvc.perform(get(CATALOG).with(organizer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/errors/forbidden"));

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = ? and detail = ?",
                Integer.class, organizerId, "GET /api/hunts")).isEqualTo(1);
    }

    @Test
    void withoutTokenGivesUnauthorized() throws Exception {
        mockMvc.perform(get(CATALOG))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/errors/unauthenticated"));
    }

    private UUID insertHunt(String title, String status, String publishedAt, String closedAt) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into hunt (id, owner_id, title, description, location, badge_label, status,
                                  created_at, updated_at, published_at, closed_at)
                values (?, ?, ?, 'Une description', 'Centre historique', 'Badge', ?, now(), now(), %s, %s)"""
                .formatted(publishedAt == null ? "null" : publishedAt, closedAt == null ? "null" : closedAt),
                id, organizerId, title, status);
        return id;
    }

    private void insertSteps(UUID huntId, int count) {
        for (int position = 1; position <= count; position++) {
            jdbcTemplate.update("""
                    insert into hunt_step (id, hunt_id, position, title, hint, type, expected_answer)
                    values (?, ?, ?, 'Étape', 'indice-secret', 'ENIGME', 'réponse-secrète')""",
                    UUID.randomUUID(), huntId, position);
        }
    }

    private RequestPostProcessor organizer() {
        return user(organizerId.toString()).roles("ORGANISATEUR");
    }

    private RequestPostProcessor player() {
        return user(playerId.toString()).roles("JOUEUR");
    }

    private UUID insertUser(String pseudo, String role) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into users (id, email, pseudo, password_hash, role, terms_accepted_at)
                values (?, ?, ?, 'pas-un-vrai-hash', ?, now())""", id, pseudo + "@exemple.fr", pseudo, role);
        return id;
    }
}
