package org.example.lootopiabackend.demo;

import java.util.UUID;

import org.example.lootopiabackend.auth.AuthService;
import org.example.lootopiabackend.auth.RegisterRequest;
import org.example.lootopiabackend.auth.Role;
import org.example.lootopiabackend.auth.User;
import org.example.lootopiabackend.auth.UserRepository;
import org.example.lootopiabackend.hunt.HuntRepository;
import org.example.lootopiabackend.hunt.HuntService;
import org.example.lootopiabackend.hunt.HuntStepService;
import org.example.lootopiabackend.hunt.StepRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Charge le jeu de démonstration (EF-033, CR-10) au démarrage, uniquement avec le profil Spring "demo" :
 * jamais par défaut, jamais en production. Tout passe par les services métier, donc par les mêmes règles
 * qu'une saisie dans l'application (BCrypt, RG-02 ; publication complète, RG-05 ; journal, RG-17).
 * <p>
 * Relancer le chargement ne crée pas de doublon : un compte est reconnu par son e-mail, une chasse par son
 * titre chez l'Organisateur de démonstration. Ce qui existe déjà n'est pas modifié.
 */
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final AuthService authService;
    private final UserRepository userRepository;
    private final HuntService huntService;
    private final HuntStepService stepService;
    private final HuntRepository huntRepository;
    private final TransactionTemplate transaction;

    public DemoDataLoader(AuthService authService, UserRepository userRepository, HuntService huntService,
            HuntStepService stepService, HuntRepository huntRepository, PlatformTransactionManager transactionManager) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.huntService = huntService;
        this.stepService = stepService;
        this.huntRepository = huntRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(ApplicationArguments args) {
        load();
    }

    /** Crée ce qui manque du jeu de démonstration. Sans effet si tout est déjà là. */
    public void load() {
        ensureAccount(DemoData.PLAYER, Role.JOUEUR);
        UUID organizerId = ensureAccount(DemoData.ORGANIZER, Role.ORGANISATEUR);
        for (DemoData.DemoHunt hunt : DemoData.HUNTS) {
            ensureHunt(organizerId, hunt);
        }
        log.info("Jeu de démonstration prêt : comptes {} et {}, mots de passe dans le README.",
                DemoData.ORGANIZER_EMAIL, DemoData.PLAYER_EMAIL);
    }

    private UUID ensureAccount(RegisterRequest request, Role expectedRole) {
        User existing = userRepository.findByEmail(request.email()).orElse(null);
        if (existing == null) {
            UUID id = authService.register(request).id();
            log.info("Compte de démonstration créé : {}", request.email());
            return id;
        }
        // Un compte créé à la main avec la même adresse mais un autre rôle rendrait le jeu incohérent.
        if (existing.getRole() != expectedRole) {
            throw new IllegalStateException("Le compte " + request.email() + " existe déjà avec le rôle "
                    + existing.getRole() + " au lieu de " + expectedRole + " : supprimez-le puis relancez.");
        }
        return existing.getId();
    }

    private void ensureHunt(UUID organizerId, DemoData.DemoHunt demo) {
        String title = demo.info().title();
        if (huntRepository.existsByOwnerIdAndTitle(organizerId, title)) {
            log.info("Chasse de démonstration déjà présente : {}", title);
            return;
        }
        // Une seule transaction par chasse : si une étape ou la publication échoue, la chasse n'est pas
        // créée à moitié, et la relance suivante la recrée en entier.
        transaction.executeWithoutResult(status -> {
            UUID huntId = huntService.create(organizerId, demo.info()).id();
            for (StepRequest step : demo.steps()) {
                stepService.add(organizerId, huntId, step);
            }
            if (demo.publish()) {
                huntService.publish(organizerId, huntId);
            }
        });
        log.info("Chasse de démonstration créée ({}) : {}", demo.publish() ? "publiée" : "brouillon", title);
    }
}
