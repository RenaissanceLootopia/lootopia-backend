package org.example.lootopiabackend.hunt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.ObjectMapper;

/** Publier une chasse complète (EF-016, UC-05, RG-04, RG-05, RG-17, RG-20). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OrganizerHuntPublishIntegrationTest {

    private static final String HUNTS = "/api/organizer/hunts";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UUID organizerId;
    private UUID otherOrganizerId;
    private UUID playerId;
    private String huntId;

    @BeforeEach
    void createAccountsAndDraft() throws Exception {
        jdbcTemplate.update("delete from hunt");
        jdbcTemplate.update("delete from audit_event");
        jdbcTemplate.update("delete from users");
        organizerId = insertUser("orga", "ORGANISATEUR");
        otherOrganizerId = insertUser("autre-orga", "ORGANISATEUR");
        playerId = insertUser("joueur", "JOUEUR");
        huntId = createDraft("Une description");
    }

    @Test
    void rg05CompleteHuntIsPublishedAndHuntPublishedIsRecorded() throws Exception {
        addStep("Le portail nord", "Comptez les lions.", "ENIGME", "sept");
        addStep("L'horloge", "Le code est sous le cadran.", "CODE_LIEU", "H1854");

        publish(organizer(), huntId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLIEE"))
                .andExpect(jsonPath("$.publishedAt").exists())
                .andExpect(jsonPath("$.steps", hasSize(2)))
                .andExpect(jsonPath("$.missing", hasSize(0)));

        assertThat(jdbcTemplate.queryForObject(
                "select status from hunt where id = ?::uuid", String.class, huntId)).isEqualTo("PUBLIEE");
        assertThat(count("select count(*) from hunt where published_at is not null and published_at = updated_at"))
                .isEqualTo(1);
        // RG-17 : l'identifiant de la chasse seulement, aucune saisie de l'Organisateur.
        assertThat(jdbcTemplate.queryForObject(
                "select detail from audit_event where type = 'HUNT_PUBLISHED' and user_id = ?",
                String.class, organizerId)).isEqualTo("huntId=" + huntId);
    }

    @Test
    void rg05HuntWithOneStepIsRefusedWithNotEnoughSteps() throws Exception {
        // DOC-02 §9.1 « Publication, chasse incomplète »
        addStep("Seule étape", "Un indice", "ENIGME", "réponse");

        publish(organizer(), huntId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/errors/conflict"))
                .andExpect(jsonPath("$.detail").value(HuntService.INCOMPLETE))
                .andExpect(jsonPath("$.missing", hasSize(1)))
                .andExpect(jsonPath("$.missing[0].code").value("NOT_ENOUGH_STEPS"))
                .andExpect(jsonPath("$.missing[0].message").value("Ajoutez au moins 2 étapes."))
                .andExpect(jsonPath("$.missing[0].position").doesNotExist());

        expectStillDraftAndNotRecorded();
    }

    @Test
    void rg05HuntWithoutDescriptionIsRefusedWithDescriptionMissing() throws Exception {
        huntId = createDraft(null);
        addStep("Étape 1", "Un indice", "ENIGME", "un");
        addStep("Étape 2", "Un indice", "CODE_LIEU", "deux");

        publish(organizer(), huntId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.missing", hasSize(1)))
                .andExpect(jsonPath("$.missing[0].code").value("DESCRIPTION_MISSING"))
                .andExpect(jsonPath("$.missing[0].message").value("Ajoutez une description."));

        expectStillDraftAndNotRecorded();
    }

    @Test
    void rg05StepWithoutHintIsRefusedWithItsPosition() throws Exception {
        addStep("Étape 1", "Un indice", "ENIGME", "un");
        addStep("Étape 2", null, "CODE_LIEU", "deux");

        publish(organizer(), huntId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.missing", hasSize(1)))
                .andExpect(jsonPath("$.missing[0].code").value("STEP_HINT_MISSING"))
                .andExpect(jsonPath("$.missing[0].message").value("Ajoutez l'indice de l'étape 2."))
                .andExpect(jsonPath("$.missing[0].position").value(2));

        expectStillDraftAndNotRecorded();
    }

    @Test
    void rg05EveryMissingItemIsListedInContractOrder() throws Exception {
        huntId = createDraft(null);
        addStep("Étape 1", null, null, null);

        publish(organizer(), huntId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.missing", hasSize(5)))
                .andExpect(jsonPath("$.missing[0].code").value("DESCRIPTION_MISSING"))
                .andExpect(jsonPath("$.missing[1].code").value("NOT_ENOUGH_STEPS"))
                .andExpect(jsonPath("$.missing[2].code").value("STEP_HINT_MISSING"))
                .andExpect(jsonPath("$.missing[3].code").value("STEP_TYPE_MISSING"))
                .andExpect(jsonPath("$.missing[4].code").value("STEP_ANSWER_MISSING"))
                .andExpect(jsonPath("$.missing[4].position").value(1));
    }

    @Test
    void publishingTwiceIsRefusedWithoutMissingList() throws Exception {
        addStep("Étape 1", "Un indice", "ENIGME", "un");
        addStep("Étape 2", "Un indice", "CODE_LIEU", "deux");
        publish(organizer(), huntId).andExpect(status().isOk());

        publish(organizer(), huntId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(HuntService.ALREADY_PUBLISHED))
                .andExpect(jsonPath("$.missing").doesNotExist());

        assertThat(count("select count(*) from audit_event where type = 'HUNT_PUBLISHED'")).isEqualTo(1);
    }

    @Test
    void closedHuntCannotBePublished() throws Exception {
        jdbcTemplate.update("""
                update hunt set status = 'CLOTUREE', published_at = now(), closed_at = now()
                where id = ?::uuid""", huntId);

        publish(organizer(), huntId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(HuntService.CLOSED_NOT_PUBLISHABLE))
                .andExpect(jsonPath("$.missing").doesNotExist());
    }

    @Test
    void rg20BadgeIsFrozenOncePublished() throws Exception {
        addStep("Étape 1", "Un indice", "ENIGME", "un");
        addStep("Étape 2", "Un indice", "CODE_LIEU", "deux");
        publish(organizer(), huntId).andExpect(status().isOk());

        mockMvc.perform(put(HUNTS + "/" + huntId).with(organizer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Titre\", \"description\": \"Une description\", "
                                + "\"badgeLabel\": \"Autre badge\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(HuntService.BADGE_FROZEN));
    }

    @Test
    void rg04OtherOrganizerCannotPublishAndAccessDeniedIsRecorded() throws Exception {
        addStep("Étape 1", "Un indice", "ENIGME", "un");
        addStep("Étape 2", "Un indice", "CODE_LIEU", "deux");

        publish(otherOrganizer(), huntId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(HuntService.NOT_OWNER));

        expectStillDraftAndNotRecorded();
        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + otherOrganizerId + "'")).isEqualTo(1);
    }

    @Test
    void rg04Rg17PlayerCannotPublishAndAccessDeniedIsRecorded() throws Exception {
        publish(player(), huntId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/errors/forbidden"));

        expectStillDraftAndNotRecorded();
        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + playerId + "' and detail = 'POST /api/organizer/hunts/" + huntId + "/publish'")).isEqualTo(1);
    }

    @Test
    void rg04UnknownHuntGivesNotFound() throws Exception {
        publish(organizer(), UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(HuntService.NOT_FOUND));
    }

    @Test
    void withoutTokenGivesUnauthorized() throws Exception {
        mockMvc.perform(post(HUNTS + "/" + huntId + "/publish")).andExpect(status().isUnauthorized());
    }

    private void expectStillDraftAndNotRecorded() {
        assertThat(jdbcTemplate.queryForObject(
                "select status from hunt where id = ?::uuid", String.class, huntId)).isEqualTo("BROUILLON");
        assertThat(count("select count(*) from hunt where published_at is not null")).isZero();
        assertThat(count("select count(*) from audit_event where type = 'HUNT_PUBLISHED'")).isZero();
    }

    private ResultActions publish(RequestPostProcessor user, String id) throws Exception {
        return mockMvc.perform(post(HUNTS + "/" + id + "/publish").with(user));
    }

    private String createDraft(String description) throws Exception {
        String body = "{\"title\": \"Titre\", \"description\": %s, \"badgeLabel\": \"Badge\"}"
                .formatted(quote(description));
        var response = mockMvc.perform(post(HUNTS).with(organizer()).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse();
        return objectMapper.readTree(response.getContentAsString()).get("id").asString();
    }

    private void addStep(String title, String hint, String type, String expectedAnswer) throws Exception {
        String body = "{\"title\": %s, \"hint\": %s, \"type\": %s, \"expectedAnswer\": %s}".formatted(
                quote(title), quote(hint), quote(type), quote(expectedAnswer));
        mockMvc.perform(post(HUNTS + "/" + huntId + "/steps").with(organizer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private RequestPostProcessor organizer() {
        return user(organizerId.toString()).roles("ORGANISATEUR");
    }

    private RequestPostProcessor otherOrganizer() {
        return user(otherOrganizerId.toString()).roles("ORGANISATEUR");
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

    private int count(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }
}
