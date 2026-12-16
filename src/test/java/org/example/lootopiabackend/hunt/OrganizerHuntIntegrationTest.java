package org.example.lootopiabackend.hunt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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

/** Lister, créer, lire et modifier ses chasses (EF-010, EF-011, EF-012, RG-04, RG-05, RG-17, RG-20, RG-26). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OrganizerHuntIntegrationTest {

    private static final String HUNTS = "/api/organizer/hunts";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UUID organizerId;
    private UUID otherOrganizerId;
    private UUID playerId;

    @BeforeEach
    void createAccounts() {
        jdbcTemplate.update("delete from hunt");
        jdbcTemplate.update("delete from audit_event");
        jdbcTemplate.update("delete from users");
        organizerId = insertUser("orga", "ORGANISATEUR");
        otherOrganizerId = insertUser("autre-orga", "ORGANISATEUR");
        playerId = insertUser("joueur", "JOUEUR");
    }

    @Test
    void organizerCreatesDraftHuntAndOwnsIt() throws Exception {
        String id = json(create(organizer(), body("Les secrets de la halle", null, null, "Maître des grains"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Les secrets de la halle"))
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.badgeLabel").value("Maître des grains"))
                // RG-05 : une chasse naît en brouillon
                .andExpect(jsonPath("$.status").value("BROUILLON"))
                .andExpect(jsonPath("$.publishedAt").doesNotExist())
                .andExpect(jsonPath("$.steps", hasSize(0)))
                .andExpect(jsonPath("$.missing[0].code").value("DESCRIPTION_MISSING"))
                .andExpect(jsonPath("$.missing[0].position").doesNotExist())
                .andExpect(jsonPath("$.missing[1].code").value("NOT_ENOUGH_STEPS"))
                .andExpect(jsonPath("$.missing", hasSize(2))))
                .get("id").asString();

        assertThat(jdbcTemplate.queryForObject("select owner_id from hunt where id = ?::uuid", UUID.class, id))
                .isEqualTo(organizerId);
        mockMvc.perform(get(HUNTS + "/" + id).with(organizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void createdHuntHasLocationHeader() throws Exception {
        var response = create(organizer(), body("Titre", null, null, "Badge")).andReturn().getResponse();
        String id = objectMapper.readTree(response.getContentAsString()).get("id").asString();

        assertThat(response.getHeader("Location")).isEqualTo(HUNTS + "/" + id);
    }

    @Test
    void rg17HuntCreatedIsRecordedWithoutPersonalData() throws Exception {
        String id = json(create(organizer(), body("Titre secret", "Une description", "Nantes", "Badge"))
                .andExpect(status().isCreated())).get("id").asString();

        List<Map<String, Object>> rows = jdbcTemplate.queryForList("select * from audit_event");
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("type")).isEqualTo("HUNT_CREATED");
        assertThat(rows.get(0).get("user_id")).isEqualTo(organizerId);
        assertThat(rows.get(0).get("detail")).isEqualTo("huntId=" + id);
    }

    @Test
    void textsAreTrimmedAndBlankOptionalFieldsBecomeNull() throws Exception {
        create(organizer(), body("  Titre  ", "   ", "", "  Badge "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Titre"))
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.location").doesNotExist())
                .andExpect(jsonPath("$.badgeLabel").value("Badge"));
    }

    @Test
    void rg04PlayerCannotCreateHuntAndAccessDeniedIsRecorded() throws Exception {
        create(player(), body("Titre", null, null, "Badge"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/errors/forbidden"));

        assertThat(count("select count(*) from hunt")).isZero();
        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + playerId + "' and detail = 'POST /api/organizer/hunts'")).isEqualTo(1);
    }

    @Test
    void rg04PlayerGetsForbiddenBeforeBodyValidation() throws Exception {
        create(player(), body("", null, null, ""))
                .andExpect(status().isForbidden());
    }

    @Test
    void rg04PlayerCannotReadHunt() throws Exception {
        String id = createDraft();

        mockMvc.perform(get(HUNTS + "/" + id).with(player()))
                .andExpect(status().isForbidden());
    }

    @Test
    void rg04OrganizerCannotReadAnotherOrganizersHunt() throws Exception {
        String id = createDraft();

        mockMvc.perform(get(HUNTS + "/" + id).with(otherOrganizer()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(HuntService.NOT_OWNER));

        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + otherOrganizerId + "'")).isEqualTo(1);
    }

    @Test
    void rg04OrganizerCannotUpdateAnotherOrganizersHunt() throws Exception {
        String id = createDraft();

        update(otherOrganizer(), id, body("Volée", null, null, "Badge"))
                .andExpect(status().isForbidden());

        assertThat(jdbcTemplate.queryForObject("select title from hunt where id = ?::uuid", String.class, id))
                .isEqualTo("Titre");
        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED'")).isEqualTo(1);
    }

    @Test
    void unknownHuntGivesNotFound() throws Exception {
        String unknown = UUID.randomUUID().toString();

        mockMvc.perform(get(HUNTS + "/" + unknown).with(organizer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("/errors/not-found"));
        update(organizer(), unknown, body("Titre", null, null, "Badge"))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutTokenGivesUnauthorized() throws Exception {
        mockMvc.perform(post(HUNTS).contentType(MediaType.APPLICATION_JSON).content(body("T", null, null, "B")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ownerReadsInformationAndStatus() throws Exception {
        String id = json(create(organizer(), body("Titre", "Une description", "Nantes", "Badge"))).get("id").asString();

        mockMvc.perform(get(HUNTS + "/" + id).with(organizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Titre"))
                .andExpect(jsonPath("$.description").value("Une description"))
                .andExpect(jsonPath("$.location").value("Nantes"))
                .andExpect(jsonPath("$.badgeLabel").value("Badge"))
                .andExpect(jsonPath("$.status").value("BROUILLON"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andExpect(jsonPath("$.closedAt").doesNotExist())
                .andExpect(jsonPath("$.missing", hasSize(1)))
                .andExpect(jsonPath("$.missing[0].code").value("NOT_ENOUGH_STEPS"));
    }

    static Stream<Arguments> tooLongFields() {
        return Stream.of(
                Arguments.of("title", body("x".repeat(101), null, null, "Badge"),
                        "Le titre ne doit pas dépasser 100 caractères."),
                Arguments.of("description", body("Titre", "x".repeat(2001), null, "Badge"),
                        "La description ne doit pas dépasser 2 000 caractères."),
                Arguments.of("location", body("Titre", null, "x".repeat(101), "Badge"),
                        "Le lieu ne doit pas dépasser 100 caractères."),
                Arguments.of("badgeLabel", body("Titre", null, null, "x".repeat(61)),
                        "Le libellé du badge ne doit pas dépasser 60 caractères."));
    }

    /** RG-26, ENF-009 : un refus par champ, sur la création comme sur la modification. */
    @ParameterizedTest(name = "RG-26 : {0} trop long")
    @MethodSource("tooLongFields")
    void rg26TooLongFieldIsRefused(String field, String body, String message) throws Exception {
        expectFieldError(create(organizer(), body), field, message);
        expectFieldError(update(organizer(), createDraft(), body), field, message);
        assertThat(count("select count(*) from hunt")).isEqualTo(1);
    }

    @Test
    void rg26MaximumLengthsAreAccepted() throws Exception {
        create(organizer(), body("x".repeat(100), "x".repeat(2000), "x".repeat(100), "x".repeat(60)))
                .andExpect(status().isCreated());
    }

    @Test
    void titleAndBadgeAreRequired() throws Exception {
        expectFieldError(create(organizer(), body("   ", null, null, "Badge")), "title", "Le titre est obligatoire.");
        expectFieldError(create(organizer(), "{\"title\": \"Titre\"}"), "badgeLabel",
                "Le libellé du badge est obligatoire.");
    }

    @Test
    void ownerUpdatesDraftInformation() throws Exception {
        String id = createDraft();
        Instant before = jdbcTemplate.queryForObject("select updated_at from hunt where id = ?::uuid",
                Timestamp.class, id).toInstant();

        update(organizer(), id, body("Nouveau titre", "Une description", "Nantes", "Nouveau badge"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Nouveau titre"))
                .andExpect(jsonPath("$.description").value("Une description"))
                .andExpect(jsonPath("$.location").value("Nantes"))
                // RG-20 : en brouillon, le badge reste modifiable
                .andExpect(jsonPath("$.badgeLabel").value("Nouveau badge"))
                .andExpect(jsonPath("$.status").value("BROUILLON"));

        Map<String, Object> row = jdbcTemplate.queryForMap("select * from hunt where id = ?::uuid", id);
        assertThat(row.get("title")).isEqualTo("Nouveau titre");
        assertThat(((Timestamp) row.get("updated_at")).toInstant()).isAfterOrEqualTo(before);
    }

    @Test
    void updateWithFullBodyClearsAbsentOptionalFields() throws Exception {
        String id = json(create(organizer(), body("Titre", "Une description", "Nantes", "Badge"))).get("id").asString();

        update(organizer(), id, "{\"title\": \"Titre\", \"badgeLabel\": \"Badge\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.location").doesNotExist());
    }

    @Test
    void rg20BadgeOfPublishedHuntCannotChange() throws Exception {
        String id = createPublished();

        update(organizer(), id, body("Titre", "Description", null, "Autre badge"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/errors/conflict"))
                .andExpect(jsonPath("$.detail").value(HuntService.BADGE_FROZEN));

        assertThat(jdbcTemplate.queryForObject("select badge_label from hunt where id = ?::uuid", String.class, id))
                .isEqualTo("Badge");
    }

    @Test
    void rg20PublishedHuntKeepsOtherFieldsEditable() throws Exception {
        String id = createPublished();

        update(organizer(), id, body("Nouveau titre", "Nouvelle description", "Nantes", "Badge"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Nouveau titre"))
                .andExpect(jsonPath("$.status").value("PUBLIEE"))
                .andExpect(jsonPath("$.publishedAt").exists())
                .andExpect(jsonPath("$.missing", hasSize(0)));
    }

    @Test
    void rg05PublishedHuntCannotLoseItsDescription() throws Exception {
        String id = createPublished();

        update(organizer(), id, body("Titre", "  ", null, "Badge"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(HuntService.DESCRIPTION_REQUIRED));
    }

    @Test
    void closedHuntCannotBeUpdated() throws Exception {
        String id = createPublished();
        jdbcTemplate.update("update hunt set status = 'CLOTUREE', closed_at = now() where id = ?::uuid", id);

        update(organizer(), id, body("Titre", "Description", null, "Badge"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(HuntService.CLOSED));
    }

    @Test
    void organizerWithoutHuntGetsEmptyList() throws Exception {
        mockMvc.perform(get(HUNTS).with(organizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rg04OrganizerListsOnlyOwnHunts() throws Exception {
        String mine = createDraft();
        create(otherOrganizer(), body("Chasse de l'autre", null, null, "Badge")).andExpect(status().isCreated());

        mockMvc.perform(get(HUNTS).with(organizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(mine));
        mockMvc.perform(get(HUNTS).with(otherOrganizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Chasse de l'autre"));
    }

    @Test
    void listGivesSummaryWithStatusAndStepCount() throws Exception {
        String id = json(create(organizer(), body("Titre", null, "Nantes", "Badge"))).get("id").asString();

        mockMvc.perform(get(HUNTS).with(organizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].title").value("Titre"))
                .andExpect(jsonPath("$[0].location").value("Nantes"))
                .andExpect(jsonPath("$[0].status").value("BROUILLON"))
                .andExpect(jsonPath("$[0].stepCount").value(0))
                .andExpect(jsonPath("$[0].updatedAt").exists())
                .andExpect(jsonPath("$[0].publishedAt").doesNotExist())
                .andExpect(jsonPath("$[0].closedAt").doesNotExist())
                // RG-05 : la mention « À compléter » de E-08 vient des manques
                .andExpect(jsonPath("$[0].missing[0].code").value("DESCRIPTION_MISSING"))
                .andExpect(jsonPath("$[0].missing[1].code").value("NOT_ENOUGH_STEPS"))
                // Un résumé : ni description, ni badge, ni étapes, donc jamais de réponse attendue
                .andExpect(jsonPath("$[0].description").doesNotExist())
                .andExpect(jsonPath("$[0].badgeLabel").doesNotExist())
                .andExpect(jsonPath("$[0].steps").doesNotExist());
    }

    @Test
    void listShowsEveryStatusMostRecentlyUpdatedFirst() throws Exception {
        String draft = createDraft();
        String published = createPublished();
        String closed = createPublished();
        jdbcTemplate.update("update hunt set status = 'CLOTUREE', closed_at = now() where id = ?::uuid", closed);
        setUpdatedAt(published, "2026-12-01T10:00:00Z");
        setUpdatedAt(closed, "2026-12-10T10:00:00Z");
        setUpdatedAt(draft, "2026-12-05T10:00:00Z");

        mockMvc.perform(get(HUNTS).with(organizer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].id").value(closed))
                .andExpect(jsonPath("$[0].status").value("CLOTUREE"))
                .andExpect(jsonPath("$[0].closedAt").exists())
                .andExpect(jsonPath("$[0].missing", hasSize(0)))
                .andExpect(jsonPath("$[1].id").value(draft))
                .andExpect(jsonPath("$[1].status").value("BROUILLON"))
                .andExpect(jsonPath("$[2].id").value(published))
                .andExpect(jsonPath("$[2].status").value("PUBLIEE"))
                .andExpect(jsonPath("$[2].publishedAt").exists())
                .andExpect(jsonPath("$[2].missing", hasSize(0)));
    }

    @Test
    void rg04PlayerCannotListHuntsAndAccessDeniedIsRecorded() throws Exception {
        createDraft();

        mockMvc.perform(get(HUNTS).with(player()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("/errors/forbidden"));

        assertThat(count("select count(*) from audit_event where type = 'ACCESS_DENIED' and user_id = '"
                + playerId + "' and detail = 'GET /api/organizer/hunts'")).isEqualTo(1);
    }

    @Test
    void listWithoutTokenGivesUnauthorized() throws Exception {
        mockMvc.perform(get(HUNTS))
                .andExpect(status().isUnauthorized());
    }

    private String createDraft() throws Exception {
        return json(create(organizer(), body("Titre", null, null, "Badge")).andExpect(status().isCreated()))
                .get("id").asString();
    }

    /** La publication arrive avec EF-016 : on passe la chasse au statut publiée directement en base. */
    private String createPublished() throws Exception {
        String id = createDraft();
        jdbcTemplate.update("""
                update hunt set status = 'PUBLIEE', description = 'Description', published_at = now()
                where id = ?::uuid""", id);
        return id;
    }

    private void setUpdatedAt(String id, String instant) {
        jdbcTemplate.update("update hunt set updated_at = ? where id = ?::uuid",
                Timestamp.from(Instant.parse(instant)), id);
    }

    private ResultActions create(RequestPostProcessor user, String body) throws Exception {
        return mockMvc.perform(post(HUNTS).with(user).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions update(RequestPostProcessor user, String id, String body) throws Exception {
        return mockMvc.perform(put(HUNTS + "/" + id).with(user).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static void expectFieldError(ResultActions result, String field, String message) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("/errors/validation"))
                .andExpect(jsonPath("$.errors", hasSize(1)))
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].message").value(message));
    }

    private static String body(String title, String description, String location, String badgeLabel) {
        return "{\"title\": %s, \"description\": %s, \"location\": %s, \"badgeLabel\": %s}".formatted(
                quote(title), quote(description), quote(location), quote(badgeLabel));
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
