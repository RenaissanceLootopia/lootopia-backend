package org.example.lootopiabackend.hunt;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** RG-05 : ce qu'il manque à un brouillon pour être publié, dans l'ordre du contrat d'API. */
class PublicationRequirementsTest {

    @Test
    void rg05DraftWithoutDescriptionNorStepsMissesBoth() {
        assertThat(PublicationRequirements.missing(draft(null), List.of()))
                .extracting(MissingItem::code)
                .containsExactly("DESCRIPTION_MISSING", "NOT_ENOUGH_STEPS");
    }

    @Test
    void rg05OneStepIsNotEnough() {
        assertThat(PublicationRequirements.missing(draft("Description"), List.of(complete(1))))
                .containsExactly(MissingItem.of("NOT_ENOUGH_STEPS", "Ajoutez au moins 2 étapes."));
    }

    @Test
    void rg05DraftWithDescriptionAndTwoCompleteStepsMissesNothing() {
        assertThat(PublicationRequirements.missing(draft("Description"), List.of(complete(1), complete(2))))
                .isEmpty();
    }

    @Test
    void rg05IncompleteStepsAreListedByPositionAfterHuntItems() {
        HuntStep onlyTitle = step(1, new StepRequest("Le portail", null, null, null));
        HuntStep withoutHint = step(2, new StepRequest("L'horloge", null, "CODE_LIEU", "H1854"));

        assertThat(PublicationRequirements.missing(draft(null), List.of(onlyTitle, withoutHint)))
                .containsExactly(
                        MissingItem.of("DESCRIPTION_MISSING", "Ajoutez une description."),
                        new MissingItem("STEP_HINT_MISSING", "Ajoutez l'indice de l'étape 1.", 1),
                        new MissingItem("STEP_TYPE_MISSING", "Choisissez le type de l'étape 1.", 1),
                        new MissingItem("STEP_ANSWER_MISSING", "Ajoutez la réponse attendue de l'étape 1.", 1),
                        new MissingItem("STEP_HINT_MISSING", "Ajoutez l'indice de l'étape 2.", 2));
    }

    private static HuntStep complete(int position) {
        return step(position, new StepRequest("Étape", "Indice", "ENIGME", "Réponse"));
    }

    private static HuntStep step(int position, StepRequest request) {
        return new HuntStep(UUID.randomUUID(), position, request);
    }

    private static Hunt draft(String description) {
        return new Hunt(UUID.randomUUID(), "Titre", description, null, "Badge", Instant.now());
    }
}
