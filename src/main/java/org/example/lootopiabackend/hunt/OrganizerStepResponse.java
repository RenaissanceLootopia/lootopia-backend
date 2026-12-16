package org.example.lootopiabackend.hunt;

import java.util.UUID;

/**
 * Étape telle que la voit son Organisateur, réponse attendue comprise. Ne sort que sur /api/organizer/**,
 * jamais vers un Joueur (RG-16).
 */
public record OrganizerStepResponse(
        UUID id,
        int position,
        String title,
        String hint,
        String type,
        String expectedAnswer) {
}
