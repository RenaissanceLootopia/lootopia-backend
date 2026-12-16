package org.example.lootopiabackend.common.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.TreeSet;

import org.example.lootopiabackend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Documentation OpenAPI et Swagger UI sous /api/docs (ADR-009). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiDocsIntegrationTest {

    private static final String SPEC = "/api/docs/openapi.json";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void specIsPublicAndListsEveryApiRoute() throws Exception {
        JsonNode paths = spec().get("paths");

        Set<String> controllerRoutes = new TreeSet<>();
        handlerMapping.getHandlerMethods().keySet().forEach(info -> info.getPatternValues().stream()
                .filter(path -> path.startsWith("/api/") && !path.startsWith("/api/docs"))
                .forEach(controllerRoutes::add));

        assertThat(controllerRoutes).contains("/api/auth/register", "/api/auth/login", "/api/me");
        assertThat(paths.propertyNames()).containsAll(controllerRoutes);
    }

    @Test
    void protectedRoutesDeclareTheBearerToken() throws Exception {
        JsonNode spec = spec();

        assertThat(spec.at("/components/securitySchemes/jeton/scheme").asString()).isEqualTo("bearer");
        // Swagger UI appelle l'API sur la même origine que la page, en local comme derrière le proxy de recette.
        assertThat(spec.at("/servers/0/url").asString()).isEqualTo("/");
        assertThat(spec.at("/paths/~1api~1me/get/security/0").has("jeton")).isTrue();
        assertThat(spec.at("/paths/~1api~1me/get/responses/401").isMissingNode()).isFalse();
        // Les routes de session s'appellent sans jeton.
        assertThat(spec.at("/paths/~1api~1auth~1login/post/security").isMissingNode()).isTrue();
    }

    @Test
    void errorsAreDocumentedWithTheRealProblemFormat() throws Exception {
        JsonNode spec = spec();

        JsonNode problem = spec.at("/components/schemas/ProblemDetail/properties");
        assertThat(problem.propertyNames()).contains("type", "title", "status", "detail", "errors", "missing",
                "retryAfterSeconds");
        assertThat(problem.has("properties")).isFalse();

        JsonNode login = spec.at("/paths/~1api~1auth~1login/post/responses");
        assertThat(login.propertyNames()).contains("200", "400", "401", "429");
        assertThat(login.at("/200/content/application~1json/schema/$ref").asString())
                .isEqualTo("#/components/schemas/LoginResponse");
        assertThat(login.at("/429/content/application~1problem+json/schema/$ref").asString())
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(spec.at("/paths/~1api~1auth~1register/post/responses").propertyNames())
                .contains("201", "400", "409");
    }

    @Test
    void swaggerUiIsPublic() throws Exception {
        String location = mockMvc.perform(get("/api/docs/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();

        mockMvc.perform(get(location)).andExpect(status().isOk());
    }

    @Test
    void apiRoutesStillRequireATokenWithDocsEnabled() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("/errors/unauthenticated"));
    }

    private JsonNode spec() throws Exception {
        return objectMapper.readTree(mockMvc.perform(get(SPEC))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }
}
