package org.example.lootopiabackend.hunt;

import java.util.UUID;

/**
 * Chasse du catalogue, vue par un Joueur (EF-020). DTO distinct de ceux de l'Organisateur : ni description,
 * ni badge, ni étapes, et donc jamais de réponse attendue (RG-16). Rien non plus sur l'Organisateur (ENF-011).
 */
public record CatalogHuntResponse(UUID id, String title, String location, int stepCount) {

    static CatalogHuntResponse from(Hunt hunt, int stepCount) {
        return new CatalogHuntResponse(hunt.getId(), hunt.getTitle(), hunt.getLocation(), stepCount);
    }
}
