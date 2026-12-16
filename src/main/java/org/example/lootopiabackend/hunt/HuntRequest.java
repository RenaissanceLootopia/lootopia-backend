package org.example.lootopiabackend.hunt;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corps de POST et PUT /api/organizer/hunts : les informations d'une chasse, toujours envoyées au complet.
 * Les textes sont nettoyés avant la validation, pour que les longueurs de RG-26 portent sur le texte enregistré.
 */
public record HuntRequest(

        @NotBlank(message = "Le titre est obligatoire.")
        @Size(max = 100, message = "Le titre ne doit pas dépasser 100 caractères.")
        String title,

        // RG-05 : facultative en brouillon, exigée pour publier.
        @Size(max = 2000, message = "La description ne doit pas dépasser 2 000 caractères.")
        String description,

        @Size(max = 100, message = "Le lieu ne doit pas dépasser 100 caractères.")
        String location,

        @NotBlank(message = "Le libellé du badge est obligatoire.")
        @Size(max = 60, message = "Le libellé du badge ne doit pas dépasser 60 caractères.")
        String badgeLabel) {

    public HuntRequest {
        title = trim(title);
        description = trimToNull(description);
        location = trimToNull(location);
        badgeLabel = trim(badgeLabel);
    }

    private static String trim(String value) {
        return value == null ? null : value.strip();
    }

    /** Un champ facultatif vide ou fait d'espaces est enregistré comme absent. */
    private static String trimToNull(String value) {
        String stripped = trim(value);
        return stripped == null || stripped.isEmpty() ? null : stripped;
    }
}
