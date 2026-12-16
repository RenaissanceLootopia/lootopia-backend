package org.example.lootopiabackend.hunt;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface HuntRepository extends JpaRepository<Hunt, UUID> {

    // Servi par l'index ix_hunt_owner (owner_id, updated_at DESC).
    List<Hunt> findByOwnerIdOrderByUpdatedAtDesc(UUID ownerId);

    // Jeu de démonstration : une chasse déjà chargée est reconnue à son titre chez son Organisateur.
    boolean existsByOwnerIdAndTitle(UUID ownerId, String title);

    // Catalogue Joueur (EF-020). Sans index dédié : le volume du prototype reste faible.
    List<Hunt> findByStatusOrderByPublishedAtDesc(HuntStatus status);

    /**
     * Verrouille la chasse jusqu'à la fin de la transaction : deux modifications d'étapes simultanées
     * passent l'une après l'autre, ce qui garde les positions continues et la limite de 20 étapes (RG-26).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Hunt h where h.id = :id")
    Optional<Hunt> findByIdForUpdate(UUID id);
}
