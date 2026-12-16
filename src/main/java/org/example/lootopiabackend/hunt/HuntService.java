package org.example.lootopiabackend.hunt;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.example.lootopiabackend.audit.AuditEventType;
import org.example.lootopiabackend.audit.AuditService;
import org.example.lootopiabackend.common.error.ApiErrorType;
import org.example.lootopiabackend.common.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chasses vues par leur Organisateur. Le rôle est déjà vérifié par SecurityConfig sur /api/organizer/** :
 * ce service ne contrôle que l'existence et la propriété de la chasse (RG-04).
 */
@Service
public class HuntService {

    static final String NOT_FOUND = "Cette chasse n'existe pas.";
    static final String NOT_OWNER = "Cette chasse ne vous appartient pas.";
    static final String CLOSED = "Une chasse clôturée ne peut plus être modifiée.";
    static final String BADGE_FROZEN = "Le libellé du badge ne peut plus être modifié après la publication.";
    static final String DESCRIPTION_REQUIRED = "Une chasse publiée doit garder une description.";

    // Les étapes arrivent avec EF-013 : pour l'instant une chasse n'en a aucune.
    private static final int NO_STEPS = 0;

    private final HuntRepository huntRepository;
    private final AuditService auditService;

    public HuntService(HuntRepository huntRepository, AuditService auditService) {
        this.huntRepository = huntRepository;
        this.auditService = auditService;
    }

    /** Crée une chasse en brouillon appartenant à l'Organisateur connecté (EF-011, RG-05). */
    @Transactional
    public OrganizerHuntResponse create(UUID organizerId, HuntRequest request) {
        Hunt hunt = new Hunt(organizerId, request.title(), request.description(), request.location(),
                request.badgeLabel(), now());
        huntRepository.saveAndFlush(hunt);
        // RG-17 : l'identifiant de la chasse suffit, ni titre ni autre saisie de l'Organisateur.
        auditService.record(AuditEventType.HUNT_CREATED, organizerId, "huntId=" + hunt.getId());
        return toResponse(hunt);
    }

    /** Chasses de l'Organisateur connecté, les plus récemment modifiées d'abord (EF-010, RG-04). */
    @Transactional(readOnly = true)
    public List<OrganizerHuntSummary> list(UUID organizerId) {
        return huntRepository.findByOwnerIdOrderByUpdatedAtDesc(organizerId).stream()
                .map(hunt -> OrganizerHuntSummary.from(hunt, NO_STEPS,
                        PublicationRequirements.missing(hunt, NO_STEPS)))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrganizerHuntResponse get(UUID organizerId, UUID huntId) {
        return toResponse(findOwned(organizerId, huntId));
    }

    /**
     * Remplace les informations de la chasse (EF-012). Une chasse publiée reste modifiable, sauf son badge
     * (RG-20) et sa description qui ne peut plus être vidée (RG-05). Une chasse clôturée ne se modifie plus.
     */
    @Transactional
    public OrganizerHuntResponse update(UUID organizerId, UUID huntId, HuntRequest request) {
        Hunt hunt = findOwned(organizerId, huntId);
        if (hunt.getStatus() == HuntStatus.CLOTUREE) {
            throw new ApiException(ApiErrorType.CONFLICT, CLOSED);
        }
        if (hunt.getStatus() == HuntStatus.PUBLIEE) {
            if (!Objects.equals(hunt.getBadgeLabel(), request.badgeLabel())) {
                throw new ApiException(ApiErrorType.CONFLICT, BADGE_FROZEN);
            }
            if (request.description() == null) {
                throw new ApiException(ApiErrorType.CONFLICT, DESCRIPTION_REQUIRED);
            }
        }
        hunt.update(request.title(), request.description(), request.location(), request.badgeLabel(), now());
        huntRepository.saveAndFlush(hunt);
        return toResponse(hunt);
    }

    /** RG-04 : chasse inexistante 404, chasse d'un autre Organisateur 403 (journalisé par le gestionnaire d'erreurs). */
    private Hunt findOwned(UUID organizerId, UUID huntId) {
        Hunt hunt = huntRepository.findById(huntId)
                .orElseThrow(() -> new ApiException(ApiErrorType.NOT_FOUND, NOT_FOUND));
        if (!hunt.isOwnedBy(organizerId)) {
            throw new ApiException(ApiErrorType.FORBIDDEN, NOT_OWNER);
        }
        return hunt;
    }

    private static OrganizerHuntResponse toResponse(Hunt hunt) {
        List<OrganizerStepResponse> steps = List.of();
        return OrganizerHuntResponse.from(hunt, steps, PublicationRequirements.missing(hunt, steps.size()));
    }

    // PostgreSQL garde les microsecondes : on tronque pour renvoyer la même date qu'une relecture.
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
