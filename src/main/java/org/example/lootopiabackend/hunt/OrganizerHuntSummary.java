package org.example.lootopiabackend.hunt;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Résumé d'une chasse pour la liste de son Organisateur (EF-010). Ni description, ni badge, ni étapes :
 * la liste ne transporte jamais les réponses attendues.
 */
public record OrganizerHuntSummary(
        UUID id,
        String title,
        String location,
        HuntStatus status,
        int stepCount,
        Instant updatedAt,
        Instant publishedAt,
        Instant closedAt,
        List<MissingItem> missing) {

    static OrganizerHuntSummary from(Hunt hunt, int stepCount, List<MissingItem> missing) {
        return new OrganizerHuntSummary(hunt.getId(), hunt.getTitle(), hunt.getLocation(), hunt.getStatus(),
                stepCount, hunt.getUpdatedAt(), hunt.getPublishedAt(), hunt.getClosedAt(), missing);
    }
}
