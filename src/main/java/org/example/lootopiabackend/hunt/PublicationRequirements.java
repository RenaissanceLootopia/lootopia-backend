package org.example.lootopiabackend.hunt;

import java.util.ArrayList;
import java.util.List;

/**
 * RG-05 : pour publier, une chasse a un titre, une description et au moins 2 étapes complètes.
 * Le titre de la chasse et celui des étapes sont obligatoires à chaque enregistrement : ils ne manquent jamais.
 */
final class PublicationRequirements {

    static final int MIN_STEPS = 2;

    private PublicationRequirements() {
    }

    /**
     * Ce qui manque pour publier, dans l'ordre du contrat d'API : description, nombre d'étapes, puis les étapes
     * par position. Toujours vide hors brouillon. Les étapes doivent être triées par position.
     */
    static List<MissingItem> missing(Hunt hunt, List<HuntStep> steps) {
        if (hunt.getStatus() != HuntStatus.BROUILLON) {
            return List.of();
        }
        List<MissingItem> missing = new ArrayList<>();
        if (hunt.getDescription() == null) {
            missing.add(MissingItem.of("DESCRIPTION_MISSING", "Ajoutez une description."));
        }
        if (steps.size() < MIN_STEPS) {
            missing.add(MissingItem.of("NOT_ENOUGH_STEPS", "Ajoutez au moins 2 étapes."));
        }
        for (HuntStep step : steps) {
            int position = step.getPosition();
            if (step.getHint() == null) {
                missing.add(new MissingItem("STEP_HINT_MISSING",
                        "Ajoutez l'indice de l'étape " + position + ".", position));
            }
            if (step.getType() == null) {
                missing.add(new MissingItem("STEP_TYPE_MISSING",
                        "Choisissez le type de l'étape " + position + ".", position));
            }
            if (step.getExpectedAnswer() == null) {
                missing.add(new MissingItem("STEP_ANSWER_MISSING",
                        "Ajoutez la réponse attendue de l'étape " + position + ".", position));
            }
        }
        return List.copyOf(missing);
    }
}
