package org.example.lootopiabackend.hunt;

import java.util.UUID;

/**
 * Étape telle que la voit son Organisateur, réponse attendue comprise. Ne sort que sur /api/organizer/**,
 * jamais vers un Joueur (RG-16) : le Joueur aura son propre objet, sans réponse attendue.
 */
public record OrganizerStepResponse(
        UUID id,
        int position,
        String title,
        String hint,
        StepType type,
        String expectedAnswer) {

    static OrganizerStepResponse from(HuntStep step) {
        return new OrganizerStepResponse(step.getId(), step.getPosition(), step.getTitle(), step.getHint(),
                step.getType(), step.getExpectedAnswer());
    }
}
