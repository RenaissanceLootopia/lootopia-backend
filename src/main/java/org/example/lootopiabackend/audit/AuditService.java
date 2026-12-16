package org.example.lootopiabackend.audit;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final int DETAIL_MAX_LENGTH = 500;

    private final AuditEventRepository repository;
    private final TransactionTemplate newTransaction;

    public AuditService(AuditEventRepository repository, PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.newTransaction = new TransactionTemplate(transactionManager);
        // L'événement doit rester même si la requête qui l'a provoqué échoue et annule sa transaction
        // (connexion refusée, accès refusé).
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Enregistre un événement sensible (RG-17). userId peut être null, par exemple pour un e-mail inconnu.
     * Le détail ne doit jamais contenir de mot de passe, de jeton, d'e-mail saisi ni d'adresse IP.
     * Une panne du journal est loguée mais ne fait jamais échouer l'appelant.
     */
    public void record(AuditEventType type, UUID userId, String detail) {
        AuditEvent event = new AuditEvent(type, userId, truncate(detail), Instant.now());
        try {
            newTransaction.executeWithoutResult(status -> repository.save(event));
        } catch (RuntimeException ex) {
            log.error("Impossible d'écrire l'événement {} dans le journal", type, ex);
        }
    }

    /** Nombre d'événements d'un type pour un compte depuis une date, par exemple les échecs de connexion (RG-23). */
    public long countSince(AuditEventType type, UUID userId, Instant since) {
        return repository.countByTypeAndUserIdAndOccurredAtAfter(type, userId, since);
    }

    /** Date du dernier événement d'un type pour un compte depuis une date, s'il y en a un. */
    public Optional<Instant> lastSince(AuditEventType type, UUID userId, Instant since) {
        return repository.findFirstByTypeAndUserIdAndOccurredAtAfterOrderByOccurredAtDesc(type, userId, since)
                .map(AuditEvent::getOccurredAt);
    }

    private static String truncate(String detail) {
        if (detail == null || detail.length() <= DETAIL_MAX_LENGTH) {
            return detail;
        }
        return detail.substring(0, DETAIL_MAX_LENGTH);
    }
}
