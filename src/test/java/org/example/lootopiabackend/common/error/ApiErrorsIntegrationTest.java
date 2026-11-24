package org.example.lootopiabackend.common.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/** Format des erreurs de l'API (DOC-02 §8, ADR-003) et règles d'accès du socle. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiErrorsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser
    void unknownRouteReturns404Problem() throws Exception {
        mockMvc.perform(get("/api/route-inexistante"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/not-found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("La ressource demandée n'existe pas."));
    }

    @Test
    void protectedRouteWithoutTokenReturns401Problem() throws Exception {
        mockMvc.perform(get("/api/test-errors/organizer-only"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/unauthenticated"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authRoutesArePublic() throws Exception {
        // Pas de 401 sans jeton : la route n'existe pas encore, on doit donc tomber sur un 404.
        mockMvc.perform(get("/api/auth/route-inexistante"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("/errors/not-found"));
    }

    @Test
    @WithMockUser(roles = "JOUEUR")
    void wrongRoleReturns403Problem() throws Exception {
        mockMvc.perform(get("/api/test-errors/organizer-only"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/forbidden"))
                .andExpect(jsonPath("$.detail").value("Vous n'avez pas accès à cette page."));
    }

    @Test
    @WithMockUser
    void unexpectedExceptionReturnsGeneric500WithoutTechnicalDetail() throws Exception {
        mockMvc.perform(get("/api/test-errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/internal"))
                .andExpect(jsonPath("$.detail").value("Une erreur est survenue, réessayez plus tard."))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("Détail technique"))));
    }

    @Test
    @WithMockUser
    void invalidFieldReturns400WithFieldList() throws Exception {
        mockMvc.perform(post("/api/test-errors/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pseudo\": \"ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/validation"))
                .andExpect(jsonPath("$.errors[0].field").value("pseudo"))
                .andExpect(jsonPath("$.errors[0].message").value("3 à 20 caractères"));
    }

    @Test
    @WithMockUser
    void businessExceptionKeepsItsTypeAndDetail() throws Exception {
        mockMvc.perform(get("/api/test-errors/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("/errors/conflict"))
                .andExpect(jsonPath("$.detail").value("Ce pseudo est déjà utilisé."));
    }

    @Test
    void corsAllowsConfiguredFrontendOnly() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));

        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://site-inconnu.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }
}
