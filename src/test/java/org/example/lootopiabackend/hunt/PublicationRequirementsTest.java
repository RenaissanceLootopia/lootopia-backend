package org.example.lootopiabackend.hunt;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** RG-05 : ce qu'il manque à un brouillon pour être publié, dans l'ordre du contrat d'API. */
class PublicationRequirementsTest {

    @Test
    void rg05DraftWithoutDescriptionNorStepsMissesBoth() {
        assertThat(PublicationRequirements.missing(draft(null), 0))
                .extracting(MissingItem::code)
                .containsExactly("DESCRIPTION_MISSING", "NOT_ENOUGH_STEPS");
    }

    @Test
    void rg05OneStepIsNotEnough() {
        assertThat(PublicationRequirements.missing(draft("Description"), 1))
                .containsExactly(MissingItem.of("NOT_ENOUGH_STEPS", "Ajoutez au moins 2 étapes."));
    }

    @Test
    void rg05DraftWithDescriptionAndTwoStepsMissesNothing() {
        assertThat(PublicationRequirements.missing(draft("Description"), 2)).isEmpty();
    }

    private static Hunt draft(String description) {
        return new Hunt(UUID.randomUUID(), "Titre", description, null, "Badge", Instant.now());
    }
}
