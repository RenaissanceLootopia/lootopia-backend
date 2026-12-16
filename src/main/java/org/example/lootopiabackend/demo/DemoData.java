package org.example.lootopiabackend.demo;

import java.util.List;

import org.example.lootopiabackend.auth.RegisterRequest;
import org.example.lootopiabackend.hunt.HuntRequest;
import org.example.lootopiabackend.hunt.StepRequest;

/**
 * Contenu du jeu de démonstration (EF-033, CR-10). Les mots de passe sont publics, documentés dans le README :
 * ils ne protègent que des comptes de démonstration et ne doivent jamais servir ailleurs.
 */
final class DemoData {

    static final String ORGANIZER_EMAIL = "organisateur.demo@lootopia.example";
    static final String ORGANIZER_PASSWORD = "Demo-Organisateur-2026";
    static final String PLAYER_EMAIL = "joueur.demo@lootopia.example";
    static final String PLAYER_PASSWORD = "Demo-Joueur-2026";

    // RG-02 : 12 caractères au moins, vérifié par DemoDataIntegrationTest.
    static final RegisterRequest ORGANIZER = new RegisterRequest(ORGANIZER_EMAIL, "OrgaDemo", ORGANIZER_PASSWORD,
            "ORGANISATEUR", true, true);
    static final RegisterRequest PLAYER = new RegisterRequest(PLAYER_EMAIL, "JoueurDemo", PLAYER_PASSWORD,
            "JOUEUR", true, true);

    /** Une chasse et ses étapes, dans l'ordre. publish indique si elle doit finir publiée ou rester en brouillon. */
    record DemoHunt(HuntRequest info, List<StepRequest> steps, boolean publish) {
    }

    static final List<DemoHunt> HUNTS = List.of(
            new DemoHunt(
                    new HuntRequest("Les secrets de l'île de Nantes",
                            "Une balade d'une heure entre les Machines de l'île et les anciens chantiers navals. "
                                    + "Ouvrez l'oeil : chaque étape cache un détail que l'on ne remarque qu'à pied.",
                            "Île de Nantes", "Explorateur de l'île"),
                    List.of(
                            new StepRequest("Le géant de bois et d'acier",
                                    "Je mesure 12 mètres, je marche lentement et je transporte des passagers sur "
                                            + "mon dos. Quel animal suis-je ?",
                                    "ENIGME", "éléphant"),
                            new StepRequest("Sous la grue jaune",
                                    "Au pied de la grue Titan jaune, une plaque porte un code de quatre chiffres. "
                                            + "Saisissez-le.",
                                    "CODE_LIEU", "1969"),
                            new StepRequest("Les anneaux du quai",
                                    "Sur le quai des Antilles, des anneaux colorés encadrent la Loire. Combien "
                                            + "en compte-t-on ? Répondez en chiffres.",
                                    "ENIGME", "18")),
                    true),
            new DemoHunt(
                    new HuntRequest("Promenade au Jardin des Plantes",
                            "Un parcours tranquille dans le Jardin des Plantes, accessible à tous. Les énigmes "
                                    + "s'appuient sur les arbres, les serres et les statues du jardin.",
                            "Jardin des Plantes, Nantes", "Botaniste en herbe"),
                    List.of(
                            new StepRequest("Le doyen du jardin",
                                    "Planté en 1807, ce géant venu d'Amérique porte de grandes fleurs blanches "
                                            + "au parfum citronné. Quel est son nom commun ?",
                                    "ENIGME", "magnolia"),
                            new StepRequest("La serre du palmarium",
                                    "À l'entrée du palmarium, un panneau affiche un code. Saisissez-le tel quel.",
                                    "CODE_LIEU", "PALM-44")),
                    true),
            // Brouillon incomplet : montre le statut et la liste des manques dans le tableau de bord Organisateur.
            new DemoHunt(
                    new HuntRequest("Brouillon : énigmes du château des ducs",
                            null, "Château des ducs de Bretagne", "Gardien du château"),
                    List.of(
                            new StepRequest("Le pont-levis",
                                    "Combien de tours compte l'enceinte du château ?", "ENIGME", null)),
                    false));

    private DemoData() {
    }
}
