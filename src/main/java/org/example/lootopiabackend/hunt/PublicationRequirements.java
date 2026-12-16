package org.example.lootopiabackend.hunt;

import java.util.ArrayList;
import java.util.List;

/**
 * RG-05 : pour publier, une chasse a un titre, une description et au moins 2 étapes complètes.
 * Le titre est obligatoire à chaque enregistrement, il ne peut donc jamais manquer.
 */
final class PublicationRequirements {

    static final int MIN_STEPS = 2;

    private PublicationRequirements() {
    }

    /** Ce qui manque pour publier, dans l'ordre du contrat d'API. Toujours vide hors brouillon. */
    static List<MissingItem> missing(Hunt hunt, int stepCount) {
        if (hunt.getStatus() != HuntStatus.BROUILLON) {
            return List.of();
        }
        List<MissingItem> missing = new ArrayList<>();
        if (hunt.getDescription() == null) {
            missing.add(MissingItem.of("DESCRIPTION_MISSING", "Ajoutez une description."));
        }
        if (stepCount < MIN_STEPS) {
            missing.add(MissingItem.of("NOT_ENOUGH_STEPS", "Ajoutez au moins 2 étapes."));
        }
        return List.copyOf(missing);
    }
}
