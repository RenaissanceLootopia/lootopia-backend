package org.example.lootopiabackend.common.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Écrit la description OpenAPI dans target/openapi.json. La CI la publie en artefact, la joint aux releases
 * et la compare à celle de la branche cible pour repérer les ruptures de contrat (ADR-010).
 */
// ErrorTestController n'existe que dans les tests : ses routes ne font pas partie du contrat.
@SpringBootTest(properties = "springdoc.paths-to-exclude=/api/test-errors/**")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiSpecExportTest {

    static final Path OUTPUT = Path.of("target", "openapi.json");

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void writesTheSpecForTheCi() throws Exception {
        String body = mockMvc.perform(get("/api/docs/openapi.json"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode spec = objectMapper.readTree(body);

        // Indentée pour rester lisible en pièce jointe de release et dans un diff.
        Files.createDirectories(OUTPUT.getParent());
        Files.writeString(OUTPUT, objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(spec) + "\n");

        assertThat(spec.get("openapi").asString()).startsWith("3.");
        assertThat(spec.get("paths").propertyNames()).contains("/api/auth/login")
                .noneMatch(path -> path.startsWith("/api/test-errors"));
    }
}
