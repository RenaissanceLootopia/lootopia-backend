package org.example.lootopiabackend.hunt;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.example.lootopiabackend.common.error.ApiErrorType;
import org.example.lootopiabackend.common.error.ApiException;
import org.example.lootopiabackend.common.error.FieldError;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Étapes d'une chasse vues par son Organisateur (EF-013, EF-014). Chaque opération verrouille la chasse,
 * vérifie qu'elle appartient à l'Organisateur (RG-04) et laisse les positions continues à partir de 1 (RG-09).
 */
@Service
public class HuntStepService {

    static final int MAX_STEPS = 20;

    static final String STEP_NOT_FOUND = "Cette étape n'existe pas.";
    static final String STEPS_LOCKED = "Les étapes ne sont modifiables que sur une chasse en brouillon.";
    static final String TOO_MANY_STEPS = "Une chasse ne peut pas avoir plus de 20 étapes.";
    static final String INVALID_ORDER = "La liste doit contenir chaque étape de la chasse une seule fois.";

    private final HuntService huntService;
    private final HuntStepRepository stepRepository;

    public HuntStepService(HuntService huntService, HuntStepRepository stepRepository) {
        this.huntService = huntService;
        this.stepRepository = stepRepository;
    }

    /** Ajoute une étape en dernière position. En brouillon, seul son titre est obligatoire (RG-05). */
    @Transactional
    public OrganizerStepResponse add(UUID organizerId, UUID huntId, StepRequest request) {
        Hunt hunt = editableHunt(organizerId, huntId);
        List<HuntStep> steps = stepRepository.findByHuntIdOrderByPosition(huntId);
        if (steps.size() >= MAX_STEPS) {
            // RG-26 : 400 sur le champ "steps", comme fixé dans le contrat d'API.
            throw new ApiException(ApiErrorType.VALIDATION, ApiErrorType.VALIDATION.defaultDetail())
                    .withProperty("errors", List.of(new FieldError("steps", TOO_MANY_STEPS)));
        }
        HuntStep step = stepRepository.save(new HuntStep(huntId, steps.size() + 1, request));
        hunt.touch(HuntService.now());
        return OrganizerStepResponse.from(step);
    }

    /** Remplace le contenu d'une étape. Sa position ne change pas. */
    @Transactional
    public OrganizerStepResponse update(UUID organizerId, UUID huntId, UUID stepId, StepRequest request) {
        Hunt hunt = editableHunt(organizerId, huntId);
        HuntStep step = findStep(huntId, stepId);
        step.update(request);
        hunt.touch(HuntService.now());
        return OrganizerStepResponse.from(step);
    }

    /** Supprime une étape : les suivantes remontent d'une position. */
    @Transactional
    public void delete(UUID organizerId, UUID huntId, UUID stepId) {
        Hunt hunt = editableHunt(organizerId, huntId);
        HuntStep deleted = findStep(huntId, stepId);
        stepRepository.delete(deleted);
        for (HuntStep step : stepRepository.findByHuntIdOrderByPosition(huntId)) {
            if (step.getPosition() > deleted.getPosition()) {
                step.moveTo(step.getPosition() - 1);
            }
        }
        hunt.touch(HuntService.now());
    }

    /**
     * RG-09 : réordonne les étapes. La liste doit contenir chaque étape de la chasse une seule fois ;
     * le front l'utilise pour les boutons Monter et Descendre de E-09.
     */
    @Transactional
    public List<OrganizerStepResponse> reorder(UUID organizerId, UUID huntId, StepOrderRequest request) {
        Hunt hunt = editableHunt(organizerId, huntId);
        Map<UUID, HuntStep> stepsById = stepRepository.findByHuntIdOrderByPosition(huntId).stream()
                .collect(Collectors.toMap(HuntStep::getId, Function.identity()));
        List<UUID> stepIds = request.stepIds();
        Set<UUID> requested = new HashSet<>(stepIds);
        if (stepIds.size() != stepsById.size() || !requested.equals(stepsById.keySet())) {
            throw new ApiException(ApiErrorType.VALIDATION, ApiErrorType.VALIDATION.defaultDetail())
                    .withProperty("errors", List.of(new FieldError("stepIds", INVALID_ORDER)));
        }
        for (int i = 0; i < stepIds.size(); i++) {
            stepsById.get(stepIds.get(i)).moveTo(i + 1);
        }
        hunt.touch(HuntService.now());
        return stepIds.stream().map(stepsById::get).map(OrganizerStepResponse::from).toList();
    }

    /**
     * Chasse de l'Organisateur, verrouillée, dont les étapes peuvent encore changer. Seul un brouillon les
     * accepte : une chasse publiée ou clôturée a figé son parcours.
     */
    private Hunt editableHunt(UUID organizerId, UUID huntId) {
        Hunt hunt = huntService.findOwnedForUpdate(organizerId, huntId);
        if (hunt.getStatus() != HuntStatus.BROUILLON) {
            throw new ApiException(ApiErrorType.CONFLICT, STEPS_LOCKED);
        }
        // TODO RG-06 : dès qu'un Joueur a rejoint la chasse, ses étapes ne sont plus modifiables (409).
        // On ne rejoint qu'une chasse publiée, déjà refusée ci-dessus : la story « Rejoindre une chasse »
        // branche ici le contrôle des participations si les étapes d'une chasse publiée deviennent modifiables.
        return hunt;
    }

    /** Une étape d'une autre chasse est traitée comme inexistante. */
    private HuntStep findStep(UUID huntId, UUID stepId) {
        return stepRepository.findById(stepId)
                .filter(step -> step.getHuntId().equals(huntId))
                .orElseThrow(() -> new ApiException(ApiErrorType.NOT_FOUND, STEP_NOT_FOUND));
    }
}
