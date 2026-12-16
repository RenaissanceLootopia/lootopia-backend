package org.example.lootopiabackend.hunt;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface HuntStepRepository extends JpaRepository<HuntStep, UUID> {

    List<HuntStep> findByHuntIdOrderByPosition(UUID huntId);

    // Pour la liste de l'Organisateur : toutes les étapes de ses chasses en une requête.
    List<HuntStep> findByHuntIdInOrderByPosition(Collection<UUID> huntIds);

    // Pour le catalogue Joueur : on compte en base, sans charger les étapes ni leurs réponses attendues.
    @Query("select new org.example.lootopiabackend.hunt.StepCount(s.huntId, count(s)) from HuntStep s "
            + "where s.huntId in :huntIds group by s.huntId")
    List<StepCount> countByHuntIds(Collection<UUID> huntIds);
}
