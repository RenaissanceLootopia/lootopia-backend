package org.example.lootopiabackend.hunt;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Chasse détaillée renvoyée à son Organisateur, avec ses étapes et ce qu'il manque pour la publier.
 * DTO réservé aux routes /api/organizer/** : le Joueur a ses propres objets (RG-16).
 */
public record OrganizerHuntResponse(
        UUID id,
        String title,
        String description,
        String location,
        String badgeLabel,
        HuntStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant publishedAt,
        Instant closedAt,
        List<OrganizerStepResponse> steps,
        List<MissingItem> missing) {

    static OrganizerHuntResponse from(Hunt hunt, List<OrganizerStepResponse> steps, List<MissingItem> missing) {
        return new OrganizerHuntResponse(hunt.getId(), hunt.getTitle(), hunt.getDescription(), hunt.getLocation(),
                hunt.getBadgeLabel(), hunt.getStatus(), hunt.getCreatedAt(), hunt.getUpdatedAt(),
                hunt.getPublishedAt(), hunt.getClosedAt(), steps, missing);
    }
}
