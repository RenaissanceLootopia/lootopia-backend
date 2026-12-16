package org.example.lootopiabackend.hunt;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HuntStepRepository extends JpaRepository<HuntStep, UUID> {

    List<HuntStep> findByHuntIdOrderByPosition(UUID huntId);

    // Pour la liste de l'Organisateur : toutes les étapes de ses chasses en une requête.
    List<HuntStep> findByHuntIdInOrderByPosition(Collection<UUID> huntIds);
}
