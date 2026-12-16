package org.example.lootopiabackend.common.openapi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** ADR-009 : en production, API_DOCS_ENABLED=false coupe la documentation. */
@SpringBootTest(properties = "API_DOCS_ENABLED=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiDocsDisabledIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void docsAreNotServed() throws Exception {
        mockMvc.perform(get("/api/docs/openapi.json")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/docs/swagger-ui.html")).andExpect(status().isNotFound());
    }
}
