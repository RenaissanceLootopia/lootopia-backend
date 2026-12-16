package org.example.lootopiabackend.hunt;

import static java.util.stream.Collectors.toMap;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Chasses vues par les Joueurs. Le rôle JOUEUR est exigé par SecurityConfig. */
@Service
public class CatalogService {

    private final HuntRepository huntRepository;
    private final HuntStepRepository stepRepository;

    public CatalogService(HuntRepository huntRepository, HuntStepRepository stepRepository) {
        this.huntRepository = huntRepository;
        this.stepRepository = stepRepository;
    }

    /**
     * Catalogue des chasses publiées, les plus récemment publiées d'abord (EF-020). RG-07 : ni brouillon ni
     * chasse clôturée. Pas de pagination dans le prototype, le volume reste faible.
     */
    @Transactional(readOnly = true)
    public List<CatalogHuntResponse> list() {
        List<Hunt> hunts = huntRepository.findByStatusOrderByPublishedAtDesc(HuntStatus.PUBLIEE);
        if (hunts.isEmpty()) {
            return List.of();
        }
        Map<UUID, Long> stepCounts = stepRepository.countByHuntIds(hunts.stream().map(Hunt::getId).toList())
                .stream()
                .collect(toMap(StepCount::huntId, StepCount::count));
        return hunts.stream()
                .map(hunt -> CatalogHuntResponse.from(hunt,
                        Math.toIntExact(stepCounts.getOrDefault(hunt.getId(), 0L))))
                .toList();
    }
}
