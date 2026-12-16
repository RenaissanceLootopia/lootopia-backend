package org.example.lootopiabackend.common.openapi;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

import org.example.lootopiabackend.common.error.ApiErrorType;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Description OpenAPI servie sous /api/docs (ADR-009). Les erreurs y sont décrites avec le format réel
 * de GlobalExceptionHandler (ADR-003) : les propriétés errors, missing et retryAfterSeconds sont à la racine.
 */
@Configuration
public class OpenApiConfig {

    static final String BEARER_SCHEME = "jeton";
    static final String PROBLEM_SCHEMA = "ProblemDetail";
    private static final String PROBLEM_MEDIA_TYPE = "application/problem+json";
    private static final String PUBLIC_PREFIX = "/api/auth/";

    @Bean
    OpenAPI lootopiaOpenApi() {
        return new OpenAPI()
                // Adresse relative : derrière le proxy de recette, springdoc verrait l'adresse interne du conteneur.
                .servers(List.of(new Server().url("/")))
                .info(new Info()
                        .title("API Lootopia")
                        .version("v1")
                        .description("Routes livrées sur develop. Les routes hors /api/auth exigent un jeton "
                                + "d'accès : le récupérer avec POST /api/auth/login, puis le saisir avec le "
                                + "bouton Authorize."))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    /**
     * Ajoute à chaque route ce que Spring Security et le gestionnaire d'erreurs font pour toutes :
     * jeton et 401 hors /api/auth, 400 dès qu'il y a un corps validé, et le format problem+json
     * sur toute réponse d'erreur déclarée dans un contrôleur.
     */
    @Bean
    OpenApiCustomizer errorResponsesCustomizer() {
        return openApi -> {
            // Ajoutés ici et pas dans le bean OpenAPI : springdoc recalcule les schémas depuis les contrôleurs
            // et écarterait ceux qu'aucune route ne renvoie directement.
            openApi.getComponents()
                    .addSchemas("FieldError", fieldErrorSchema())
                    .addSchemas(PROBLEM_SCHEMA, problemSchema());
            openApi.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
                ApiResponses responses = operation.getResponses();
                if (!path.startsWith(PUBLIC_PREFIX)) {
                    operation.addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
                    addIfMissing(responses, ApiErrorType.UNAUTHENTICATED);
                }
                if (operation.getRequestBody() != null) {
                    addIfMissing(responses, ApiErrorType.VALIDATION);
                }
                useProblemContent(operation);
            }));
        };
    }

    private static void addIfMissing(ApiResponses responses, ApiErrorType errorType) {
        String code = String.valueOf(errorType.status().value());
        if (!responses.containsKey(code)) {
            responses.addApiResponse(code, new ApiResponse().description(errorType.title()));
        }
    }

    private static void useProblemContent(Operation operation) {
        operation.getResponses().forEach((code, response) -> {
            if (code.startsWith("4") || code.startsWith("5")) {
                response.setContent(new Content().addMediaType(PROBLEM_MEDIA_TYPE,
                        new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA))));
            }
        });
    }

    private static Schema<?> fieldErrorSchema() {
        return new ObjectSchema()
                .description("Un champ refusé et la règle qu'il ne respecte pas.")
                .properties(Map.of(
                        "field", new StringSchema().example("email"),
                        "message", new StringSchema().example("L'e-mail n'est pas valide.")))
                .required(List.of("field", "message"));
    }

    private static Schema<?> problemSchema() {
        return new ObjectSchema()
                .description("Erreur au format RFC 9457 (ADR-003).")
                .addProperty("type", new StringSchema().example("/errors/validation"))
                .addProperty("title", new StringSchema().example("Requête invalide"))
                .addProperty("status", new IntegerSchema().example(400))
                .addProperty("detail", new StringSchema()
                        .example("Certains champs ne respectent pas les règles attendues."))
                .addProperty("instance", new StringSchema().example("/api/auth/register")
                        .description("Chemin de la requête, quand Spring le renseigne."))
                .addProperty("errors", new ArraySchema()
                        .items(new Schema<>().$ref("#/components/schemas/FieldError"))
                        .description("Erreurs 400 seulement : les champs fautifs."))
                .addProperty("missing", new ArraySchema()
                        .items(new StringSchema())
                        .description("Conflits 409 de publication seulement : ce qui manque à la chasse."))
                .addProperty("retryAfterSeconds", new IntegerSchema()
                        .description("Erreurs 429 seulement : secondes à attendre avant de réessayer."))
                .required(List.of("type", "title", "status", "detail"));
    }
}
