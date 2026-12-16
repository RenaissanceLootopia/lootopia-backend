package org.example.lootopiabackend.hunt;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corps de POST et PUT .../steps : une étape, toujours envoyée au complet. En brouillon seul le titre est
 * obligatoire, le reste est exigé à la publication (RG-05).
 * Le type est reçu en texte et non en enum : une valeur inconnue donne ainsi une erreur 400 sur le champ "type".
 */
public record StepRequest(

        @NotBlank(message = "Le titre de l'étape est obligatoire.")
        @Size(max = 100, message = "Le titre de l'étape ne doit pas dépasser 100 caractères.")
        String title,

        @Size(max = 500, message = "L'indice ne doit pas dépasser 500 caractères.")
        String hint,

        // RG-19
        @Schema(allowableValues = {"ENIGME", "CODE_LIEU"})
        @Pattern(regexp = "ENIGME|CODE_LIEU", message = "Le type doit être ENIGME ou CODE_LIEU.")
        String type,

        // RG-10 : seuls les espaces aux extrémités sont retirés, la casse et les accents sont conservés.
        @Size(max = 100, message = "La réponse attendue ne doit pas dépasser 100 caractères.")
        String expectedAnswer) {

    public StepRequest {
        title = title == null ? null : title.strip();
        hint = trimToNull(hint);
        type = trimToNull(type);
        expectedAnswer = trimToNull(expectedAnswer);
    }

    StepType stepType() {
        return type == null ? null : StepType.valueOf(type);
    }

    /** Un champ facultatif vide ou fait d'espaces est enregistré comme absent. */
    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
