package org.example.lootopiabackend.hunt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Ajouter, modifier, supprimer et réordonner les étapes d'une chasse (EF-013, EF-014, RG-04, RG-05, RG-09, RG-10, RG-19, RG-26). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OrganizerStepIntegrationTest {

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
        huntId = createDraft(organizer());
    }

    @Test
    void rg19OwnerAddsEnigmaThenPlaceCodeAtPositionsOneAndTwo() throws Exception {
        addStep(organizer(), huntId, step("Le portail nord", "Comptez les lions.", "ENIGME", "sept"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.position").value(1))
                .andExpect(jsonPath("$.title").value("Le portail nord"))
                .andExpect(jsonPath("$.hint").value("Comptez les lions."))
                .andExpect(jsonPath("$.type").value("ENIGME"))
                .andExpect(jsonPath("$.expectedAnswer").value("sept"));
        addStep(organizer(), huntId, step("L'horloge", "Le code est sous le cadran.", "CODE_LIEU", "H1854"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(2))
                .andExpect(jsonPath("$.type").value("CODE_LIEU"));

        readHunt()
                .andExpect(jsonPath("$.steps", hasSize(2)))
                .andExpect(jsonPath("$.steps[0].title").value("Le portail nord"))
                .andExpect(jsonPath("$.steps[1].title").value("L'horloge"));
    }

    @Test
    void createdStepHasLocationHeader() throws Exception {
        var response = addStep(organizer(), huntId, step("Étape", null, null, null)).andReturn().getResponse();
        String stepId = objectMapper.readTree(response.getContentAsString()).get("id").asString();

        assertThat(response.getHeader("Location")).isEqualTo(HUNTS + "/" + huntId + "/steps/" + stepId);
    }

    @Test
    void rg10ExpectedAnswerIsReturnedAsTyped() throws Exception {
        String stepId = addComplete("Étape", "  Château d'Éole  ");

        readHunt().andExpect(jsonPath("$.steps[0].expectedAnswer").value("Château d'Éole"));
        assertThat(jdbcTemplate.queryForObject("select expected_answer from hunt_step where id = ?::uuid",
                String.class, stepId)).isEqualTo("Château d'Éole");
    }

    @Test
    void rg05IncompleteStepIsAcceptedInDraftAndListedAsMissing() throws Exception {
        addStep(organizer(), huntId, step("Seulement un titre", "  ", "", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hint").doesNotExist())
                .andExpect(jsonPath("$.type").doesNotExist())
                .andExpect(jsonPath("$.expectedAnswer").doesNotExist());

        readHunt()
                .andExpect(jsonPath("$.missing[0].code").value("DESCRIPTION_MISSING"))
                .andExpect(jsonPath("$.missing[1].code").value("NOT_ENOUGH_STEPS"))
                .andExpect(jsonPath("$.missing[2].code").value("STEP_HINT_MISSING"))
                .andExpect(jsonPath("$.missing[2].position").value(1))
                .andExpect(jsonPath("$.missing[3].code").value("STEP_TYPE_MISSING"))
                .andExpect(jsonPath("$.missing[4].code").value("STEP_ANSWER_MISSING"))
                .andExpect(jsonPath("$.missing", hasSize(5)));
    }

    @Test
    void stepTitleIsRequired() throws Exception {
        expectFieldError(addStep(organizer(), huntId, step("   ", null, null, null)), "title",
                "Le titre de l'étape est obligatoire.");
    }

    @Test
    void ownerUpdatesStepWithoutChangingItsPosition() throws Exception {
        addComplete("Première", "un");
        String second = addComplete("Deuxième", "deux");

        updateStep(organizer(), huntId, second, step("Deuxième modifiée", "Autre indice", "CODE_LIEU", "B12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(second))
                .andExpect(jsonPath("$.position").value(2))
                .andExpect(jsonPath("$.title").value("Deuxième modifiée"))
                .andExpect(jsonPath("$.hint").value("Autre indice"))
                .andExpect(jsonPath("$.type").value("CODE_LIEU"))
                .andExpect(jsonPath("$.expectedAnswer").value("B12"));
    }

    @Test
    void updateWithFullBodyClearsAbsentOptionalFields() throws Exception {
        String stepId = addComplete("Étape", "réponse");

        updateStep(organizer(), huntId, stepId, "{\"title\": \"Étape\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hint").doesNotExist())
                .andExpect(jsonPath("$.type").doesNotExist())
                .andExpect(jsonPath("$.expectedAnswer").doesNotExist());
    }

    @Test
    void rg09DeletingStepRenumbersRemainingStepsWithoutGap() throws Exception {
        String first = addComplete("Première", "un");
        String second = addComplete("Deuxième", "deux");
        String third = addComplete("Troisième", "trois");

        mockMvc.perform(delete(stepUrl(huntId, second)).with(organizer()))
                .andExpect(status().isNoContent());

        readHunt()
                .andExpect(jsonPath("$.steps", hasSize(2)))
                .andExpect(jsonPath("$.steps[0].id").value(first))
                .andExpect(jsonPath("$.steps[0].position").value(1))
                .andExpect(jsonPath("$.steps[1].id").value(third))
                .andExpect(jsonPath("$.steps[1].position").value(2));

        // Un nouvel ajout reprend après la dernière position, sans trou.
        addStep(organizer(), huntId, step("Quatrième", null, null, null))
                .andExpect(jsonPath("$.position").value(3));
    }

    @Test
    void rg09MovingStepUpAndDownChangesReadOrder() throws Exception {
        String first = addComplete("Première", "un");
        String second = addComplete("Deuxième", "deux");
        String third = addComplete("Troisième", "trois");

        // « Monter » la troisième étape : elle échange sa place avec la deuxième.
        reorder(organizer(), huntId, List.of(first, third, second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[1].id").value(third))
                .andExpect(jsonPath("$[1].position").value(2))
                .andExpect(jsonPath("$[2].id").value(second))
                .andExpect(jsonPath("$[2].position").value(3))
                .andExpect(jsonPath("$[2].expectedAnswer").value("deux"));

        // « Descendre » la première étape.
        reorder(organizer(), huntId, List.of(third, first, second)).andExpect(status().isOk());

        readHunt()
                .andExpect(jsonPath("$.steps[0].id").value(third))
                .andExpect(jsonPath("$.steps[0].position").value(1))
                .andExpect(jsonPath("$.steps[1].id").value(first))
                .andExpect(jsonPath("$.steps[1].position").value(2))
                .andExpect(jsonPath("$.steps[2].id").value(second))
                .andExpect(jsonPath("$.steps[2].position").value(3));
    }

    @Test
    void rg09IncompleteOrDuplicatedOrForeignOrderIsRefused() throws Exception {
        String first = addComplete("Première", "un");
        String second = addComplete("Deuxième", "deux");
        String otherHunt = createDraft(organizer());
        String foreign = json(addStep(organizer(), otherHunt, step("Ailleurs", null, null, null))).get("id").asString();

        for (List<String> order : List.of(List.of(first), List.of(first, first), List.of(first, second, second),
                List.of(first, foreign), List.of(first, second, foreign))) {
            expectFieldError(reorder(organizer(), huntId, order), "stepIds", HuntStepService.INVALID_ORDER);
        }
        expectFieldError(mockMvc.perform(put(stepUrl(huntId, "order")).with(organizer())
                .contentType(MediaType.APPLICATION_JSON).content("{}")), "stepIds",
                "La liste des étapes est obligatoire.");

        readHunt().andExpect(jsonPath("$.steps[0].id").value(first));
    }

    @Test
    void rg26TwentyFirstStepIsRefused() throws Exception {
        for (int i = 1; i <= 20; i++) {
            addStep(organizer(), huntId, step("Étape " + i, null, null, null))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.position").value(i));
        }

        expectFieldError(addStep(organizer(), huntId, step("Étape 21", null, null, null)), "steps",
                HuntStepService.TOO_MANY_STEPS);
        assertThat(count("select count(*) from hunt_step")).isEqualTo(20);
    }

    static Stream<Arguments> invalidFields() {
        return Stream.of(
                Arguments.of("title", step("x".repeat(101), null, null, null),
                        "Le titre de l'étape ne doit pas dépasser 100 caractères."),
                Arguments.of("hint", step("Titre", "x".repeat(501), null, null),
                        "L'indice ne doit pas dépasser 500 caractères."),
                Arguments.of("expectedAnswer", step("Titre", null, null, "x".repeat(101)),
                        "La réponse attendue ne doit pas dépasser 100 caractères."),
                Arguments.of("type", step("Titre", null, "QCM", null),
                        "Le type doit être ENIGME ou CODE_LIEU."),
                Arguments.of("type", step("Titre", null, "enigme", null),
                        "Le type doit être ENIGME ou CODE_LIEU."));
    }

    /** RG-26 pour les longueurs, RG-19 pour le type : un refus par champ, à l'ajout comme à la modification. */
    @ParameterizedTest(name = "RG-26, RG-19 : {0} refusé")
    @MethodSource("invalidFields")
    void rg26AndRg19InvalidFieldIsRefused(String field, String body, String message) throws Exception {
        String stepId = addComplete("Étape", "réponse");

        expectFieldError(addStep(organizer(), huntId, body), field, message);
        expectFieldError(updateStep(organizer(), huntId, stepId, body), field, message);
        assertThat(count("select count(*) from hunt_step")).isEqualTo(1);
    }

    @Test
    void rg26MaximumLengthsAreAccepted() throws Exception {
        addStep(organizer(), huntId, step("x".repeat(100), "x".repeat(500), "ENIGME", "x".repeat(100)))
                .andExpect(status().isCreated());
    }

    @Test
    void rg04OtherOrganizerCannotManageStepsAndAccessDeniedIsRecorded() throws Exception {
        String stepId = addComplete("Étape", "réponse");

        addStep(otherOrganizer(), huntId, step("Volée", null, null, null)).andExpect(status().isForbidden());
        updateStep(otherOrganizer(), huntId, stepId, step("Volée", null, null, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(HuntService.NOT_OWNER));
        mockMvc.perform(delete(stepUrl(huntId, stepId)).with(otherOrganizer())).andExpect(status().isForbidden());
        reorder(otherOrganizer(), huntId, List.of(stepId)).andExpect(status().isForbidden());

        assertThat(count("select count(*) from hunt_step")).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select title from hunt_step where id = ?::uuid", String.class, stepId))
                .isEqualTo("Étape");
        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + otherOrganizerId + "'")).isEqualTo(4);
    }

    @Test
    void rg04PlayerCannotManageStepsAndAccessDeniedIsRecorded() throws Exception {
        String stepId = addComplete("Étape", "réponse");

        addStep(player(), huntId, step("Étape", null, null, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/errors/forbidden"));
        updateStep(player(), huntId, stepId, step("Étape", null, null, null)).andExpect(status().isForbidden());
        mockMvc.perform(delete(stepUrl(huntId, stepId)).with(player())).andExpect(status().isForbidden());
        reorder(player(), huntId, List.of(stepId)).andExpect(status().isForbidden());

        assertThat(count("select count(*) from hunt_step")).isEqualTo(1);
        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + playerId + "' and detail = 'POST /api/organizer/hunts/" + huntId + "/steps'")).isEqualTo(1);
        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + playerId + "'")).isEqualTo(4);
    }

    @Test
    void withoutTokenGivesUnauthorized() throws Exception {
        mockMvc.perform(post(stepUrl(huntId, "")).contentType(MediaType.APPLICATION_JSON)
                        .content(step("Étape", null, null, null)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rg04UnknownHuntGivesNotFound() throws Exception {
        String unknown = UUID.randomUUID().toString();

        addStep(organizer(), unknown, step("Étape", null, null, null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(HuntService.NOT_FOUND));
        reorder(organizer(), unknown, List.of()).andExpect(status().isNotFound());
    }

    @Test
    void stepOfAnotherHuntOrUnknownStepGivesNotFound() throws Exception {
        String otherHunt = createDraft(organizer());
        String foreign = json(addStep(organizer(), otherHunt, step("Ailleurs", null, null, null))).get("id").asString();

        updateStep(organizer(), huntId, foreign, step("Déplacée", null, null, null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(HuntStepService.STEP_NOT_FOUND));
        mockMvc.perform(delete(stepUrl(huntId, foreign)).with(organizer())).andExpect(status().isNotFound());
        mockMvc.perform(delete(stepUrl(huntId, UUID.randomUUID().toString())).with(organizer()))
                .andExpect(status().isNotFound());

        assertThat(jdbcTemplate.queryForObject("select title from hunt_step where id = ?::uuid", String.class, foreign))
                .isEqualTo("Ailleurs");
    }

    @Test
    void stepsOfPublishedOrClosedHuntCannotChange() throws Exception {
        String stepId = addComplete("Étape", "réponse");
        jdbcTemplate.update("""
                update hunt set status = 'PUBLIEE', description = 'Description', published_at = now()
                where id = ?::uuid""", huntId);

        addStep(organizer(), huntId, step("Étape", null, null, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/errors/conflict"))
                .andExpect(jsonPath("$.detail").value(HuntStepService.STEPS_LOCKED));
        updateStep(organizer(), huntId, stepId, step("Changée", null, null, null)).andExpect(status().isConflict());
        mockMvc.perform(delete(stepUrl(huntId, stepId)).with(organizer())).andExpect(status().isConflict());
        reorder(organizer(), huntId, List.of(stepId)).andExpect(status().isConflict());

        jdbcTemplate.update("update hunt set status = 'CLOTUREE', closed_at = now() where id = ?::uuid", huntId);
        addStep(organizer(), huntId, step("Étape", null, null, null)).andExpect(status().isConflict());

        assertThat(jdbcTemplate.queryForObject("select title from hunt_step where id = ?::uuid", String.class, stepId))
                .isEqualTo("Étape");
    }

    @Test
    void listCountsStepsOfEachHunt() throws Exception {
        addComplete("Première", "un");
        addComplete("Deuxième", "deux");
        jdbcTemplate.update("update hunt set description = 'Description' where id = ?::uuid", huntId);
        createDraft(organizer());

        mockMvc.perform(get(HUNTS).with(organizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + huntId + "')].stepCount").value(2))
                // RG-05 : deux étapes complètes et une description, plus rien ne manque
                .andExpect(jsonPath("$[?(@.id == '" + huntId + "')].missing[*]", hasSize(0)))
                .andExpect(jsonPath("$[?(@.id != '" + huntId + "')].stepCount").value(0));
    }

    /**
     * EF-010 : la liste des chasses est triée par date de dernière modification, donc chaque opération sur
     * les étapes (ajout, modification, suppression, nouvel ordre) avance cette date.
     */
    @ParameterizedTest(name = "EF-010 : {0} une étape avance la date de modification de la chasse")
    @MethodSource("stepOperations")
    void changingStepsUpdatesHuntModificationDate(String operation) throws Exception {
        String first = addComplete("Première", "un");
        String second = addComplete("Deuxième", "deux");
        Instant before = Instant.parse("2026-12-01T10:00:00Z");
        jdbcTemplate.update("update hunt set updated_at = ? where id = ?::uuid", Timestamp.from(before), huntId);

        switch (operation) {
            case "ajouter" -> addComplete("Troisième", "trois");
            case "modifier" -> updateStep(organizer(), huntId, first, step("Nouveau titre", null, null, null))
                    .andExpect(status().isOk());
            case "supprimer" -> mockMvc.perform(delete(stepUrl(huntId, first)).with(organizer()))
                    .andExpect(status().isNoContent());
            case "réordonner" -> reorder(organizer(), huntId, List.of(second, first)).andExpect(status().isOk());
            default -> throw new IllegalArgumentException(operation);
        }

        Instant updatedAt = jdbcTemplate.queryForObject("select updated_at from hunt where id = ?::uuid",
                Timestamp.class, huntId).toInstant();
        assertThat(updatedAt).isAfter(before);
    }

    static Stream<String> stepOperations() {
        return Stream.of("ajouter", "modifier", "supprimer", "réordonner");
    }

    private ResultActions readHunt() throws Exception {
        return mockMvc.perform(get(HUNTS + "/" + huntId).with(organizer())).andExpect(status().isOk());
    }

    private String createDraft(RequestPostProcessor user) throws Exception {
        return json(mockMvc.perform(post(HUNTS).with(user).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Titre\", \"badgeLabel\": \"Badge\"}"))
                .andExpect(status().isCreated())).get("id").asString();
    }

    private String addComplete(String title, String expectedAnswer) throws Exception {
        return json(addStep(organizer(), huntId, step(title, "Un indice", "ENIGME", expectedAnswer))
                .andExpect(status().isCreated())).get("id").asString();
    }

    private ResultActions addStep(RequestPostProcessor user, String hunt, String body) throws Exception {
        return mockMvc.perform(post(HUNTS + "/" + hunt + "/steps").with(user)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions updateStep(RequestPostProcessor user, String hunt, String stepId, String body)
            throws Exception {
        return mockMvc.perform(put(stepUrl(hunt, stepId)).with(user)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions reorder(RequestPostProcessor user, String hunt, List<String> stepIds) throws Exception {
        return mockMvc.perform(put(stepUrl(hunt, "order")).with(user)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("stepIds", stepIds))));
    }

    private static String stepUrl(String hunt, String stepId) {
        return HUNTS + "/" + hunt + "/steps" + (stepId.isEmpty() ? "" : "/" + stepId);
    }

    private static void expectFieldError(ResultActions result, String field, String message) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/validation"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].message").value(message));
    }

    private static String step(String title, String hint, String type, String expectedAnswer) {
        return "{\"title\": %s, \"hint\": %s, \"type\": %s, \"expectedAnswer\": %s}".formatted(
                quote(title), quote(hint), quote(type), quote(expectedAnswer));
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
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
